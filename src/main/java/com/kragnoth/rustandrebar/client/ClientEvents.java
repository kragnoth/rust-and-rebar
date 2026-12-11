package com.kragnoth.rustandrebar.client;

import com.kragnoth.rustandrebar.ContainerBlock;
import com.kragnoth.rustandrebar.RustAndRebar;
import net.minecraft.resources.ResourceLocation;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Client side of Rust & Rebar: the big-texture model wrapper and the connected frames (casing, shipping containers). */
@Mod(value = RustAndRebar.MODID, dist = Dist.CLIENT)
public final class ClientEvents {
    /** Blocks drawn with the connected casing frame (Create compat adds its encased blocks). */
    public static final Set<String> CASING_BLOCKS = new HashSet<>(Set.of("rusted_casing"));

    public ClientEvents(IEventBus modBus) {
        modBus.addListener(ClientEvents::wrapCasings); // before the big-texture wrapper, so that goes outside it
        modBus.addListener(ClientEvents::wrapModels);
        modBus.addListener(ClientEvents::blockColours);
        modBus.addListener(ClientEvents::itemColours);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ClientEvents::paintTooltip);
        if (net.neoforged.fml.ModList.get().isLoaded("create")) {
            com.kragnoth.rustandrebar.compat.create.client.CreateClient.init(modBus);
        }
    }

    private static void wrapCasings(ModelEvent.ModifyBakingResult event) {
        for (Map.Entry<ModelResourceLocation, BakedModel> e : event.getModels().entrySet()) {
            if (!RustAndRebar.MODID.equals(e.getKey().id().getNamespace())) {
                continue;
            }
            String path = e.getKey().id().getPath();
            if (CASING_BLOCKS.contains(path)) {
                e.setValue(new CasingModel(e.getValue()));
            } else if (path.endsWith("_container_wall") || path.endsWith("_container_doors")) {
                // shipping containers: rails, posts and corner castings wherever the box ends, per finish
                String finish = path.substring(0, path.indexOf("_container_"));
                ResourceLocation ct = ResourceLocation.fromNamespaceAndPath(RustAndRebar.MODID, "block/" + finish + "_container_ct");
                e.setValue(new CasingModel(e.getValue(), ct, ContainerBlock::sameContainer));
            }
        }
    }

    /** Paintable blocks: their paint layer (tint index 0) takes the colour of their {@link com.kragnoth.rustandrebar.Paint}. */
    private static void blockColours(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event) {
        net.minecraft.world.level.block.Block[] blocks = RustAndRebar.PAINTABLE.stream().map(b -> b.get())
                .toArray(net.minecraft.world.level.block.Block[]::new);
        event.register((state, level, pos, tint) -> tint == 0 && state.hasProperty(com.kragnoth.rustandrebar.Paint.PROPERTY)
                ? state.getValue(com.kragnoth.rustandrebar.Paint.PROPERTY).rgb() : -1, blocks);
    }

    /** The paintbrush's bristles (layer 1) show what it's loaded with; a clean brush has plain hog bristles. */
    private static void itemColours(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> {
            if (tint != 1) {
                return -1;
            }
            net.minecraft.world.item.DyeColor dye = com.kragnoth.rustandrebar.PaintbrushItem.colour(stack);
            boolean roller = stack.getItem() == RustAndRebar.PAINT_ROLLER.get();
            return 0xFF000000 | (dye == null ? (roller ? 0xE4E0D4 : 0xCDBB96) : com.kragnoth.rustandrebar.Paint.of(dye).rgb());
        }, RustAndRebar.PAINTBRUSH.get(), RustAndRebar.PAINT_ROLLER.get());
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

    /** Every Rust & Rebar block and item model gets the big-texture wrapper (it leaves 16 px textures alone). */
    private static void wrapModels(ModelEvent.ModifyBakingResult event) {
        for (Map.Entry<ModelResourceLocation, BakedModel> e : event.getModels().entrySet()) {
            if (RustAndRebar.MODID.equals(e.getKey().id().getNamespace()) && !(e.getValue() instanceof TiledModel)) {
                e.setValue(new TiledModel(e.getValue()));
            }
        }
    }
}
