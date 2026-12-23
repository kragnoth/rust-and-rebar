package com.kragnoth.rustandrebar.client;

import com.kragnoth.rustandrebar.ContainerBlock;
import com.kragnoth.rustandrebar.Paint;
import com.kragnoth.rustandrebar.RustAndRebar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;

/** Client side of Rust & Rebar: the big-texture model wrapper and the connected frames (casing, shipping containers). */
@Mod(value = RustAndRebar.MODID, dist = Dist.CLIENT)
public final class ClientEvents {
    /** Blocks drawn with the connected casing frame (the Create and Slagworks compat adds its encased blocks). */
    public static final Set<String> CASING_BLOCKS = new HashSet<>(Set.of("rusted_casing"));

    public ClientEvents(IEventBus modBus) {
        modBus.addListener(ClientEvents::wrapModels);
        modBus.addListener(ClientEvents::blockColours);
        modBus.addListener(ClientEvents::itemColours);
        modBus.addListener(ClientEvents::itemModels);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ClientEvents::paintTooltip);
        RustAndRebar.compat("compat.slagworks.client.SlagworksClient", "compat.create.client.CreateClient", modBus);
    }

    /** Paintable blocks: their paint layer (tint index 0) takes the colour of their {@link Paint}. */
    private static final BlockTintSource PAINT = new BlockTintSource() {
        @Override
        public int color(BlockState state) {
            return state.hasProperty(Paint.PROPERTY) ? ARGB.opaque(state.getValue(Paint.PROPERTY).rgb()) : -1;
        }

        @Override
        public Set<Property<?>> relevantProperties() {
            return Set.of(Paint.PROPERTY);
        }
    };

    private static void blockColours(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(PAINT), RustAndRebar.PAINTABLE.stream().map(b -> b.get()).toArray(Block[]::new));
    }

    private static void itemColours(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(Identifier.fromNamespaceAndPath(RustAndRebar.MODID, "brush_paint"), BrushPaintTint.CODEC);
    }

    private static void itemModels(RegisterItemModelsEvent event) {
        event.register(Identifier.fromNamespaceAndPath(RustAndRebar.MODID, "tiled"), TiledItemModel.CODEC);
    }

    /**
     * Every Rust & Rebar block model gets the big-texture wrapper (it leaves 16 px textures alone), and inside it the
     * casings and shipping containers their connected frames. Item models do the same through {@link TiledItemModel}.
     */
    private static void wrapModels(ModelEvent.ModifyBakingResult event) {
        event.getBakingResult().blockStateModels().replaceAll((state, model) -> {
            Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!RustAndRebar.MODID.equals(id.getNamespace())) {
                return model;
            }
            String path = id.getPath();
            if (CASING_BLOCKS.contains(path)) {
                model = new CasingModel(model);
            } else if (path.endsWith("_container_wall") || path.endsWith("_container_doors")) {
                // shipping containers: rails, posts and corner castings wherever the box ends, per finish
                model = new CasingModel(model, ContainerBlock::sameContainer);
            }
            return new TiledModel(model);
        });
    }

    /** A painted block picked up keeps its paint (in its block state); say which. */
    private static void paintTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        net.minecraft.world.item.component.BlockItemStateProperties props =
                event.getItemStack().get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
        if (props == null) {
            return;
        }
        String paint = props.properties().get("paint");
        if (paint != null && !"none".equals(paint)) {
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(
                    "fresh".equals(props.properties().get("coat")) ? "tooltip.rustandrebar.painted_fresh" : "tooltip.rustandrebar.painted",
                    net.minecraft.network.chat.Component.translatable("color.minecraft." + paint))
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
