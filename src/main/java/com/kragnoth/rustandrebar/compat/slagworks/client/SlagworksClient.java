package com.kragnoth.rustandrebar.compat.slagworks.client;

import com.kragnoth.rustandrebar.client.ClientEvents;
import com.kragnoth.rustandrebar.compat.slagworks.SlagworksCompat;
import com.kragnoth.slagworks.AllPartialModels;
import com.kragnoth.slagworks.AllVisuals;
import com.kragnoth.slagworks.content.fluids.pipes.TransparentStraightPipeRenderer;
import com.kragnoth.slagworks.content.fluids.pump.PumpBlock;
import com.kragnoth.slagworks.content.fluids.pump.PumpRenderer;
import com.kragnoth.slagworks.content.kinetics.base.RotatingVisual;
import com.kragnoth.slagworks.foundation.item.KineticStats;
import com.kragnoth.slagworks.foundation.item.TooltipModifier;
import java.util.List;
import java.util.Set;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of the Slagworks blocks: connected frames on the encased ones, the pipes' flanges, and the sight glass and pump renderers. */
public final class SlagworksClient {
    private SlagworksClient() {}

    public static void init(IEventBus modBus) {
        ClientEvents.CASING_BLOCKS.addAll(Set.of("rusted_casing_encased_fluid_pipe", "rusted_encased_shaft", "rusted_encased_cogwheel",
                "rusted_encased_large_cogwheel"));
        modBus.addListener(RustedPipeModel::register);
        modBus.addListener(EventPriority.LOW, RustedPipeModel::wrap);
        modBus.addListener(SlagworksClient::renderers);
        modBus.addListener(SlagworksClient::setup);
    }

    /** What Slagworks does for its own pump: the turning part as a Flywheel instance, and speed and stress in the item's tooltip. */
    private static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            AllVisuals.visual(SlagworksCompat.PUMP_BE.get(),
                    RotatingVisual.facing(AllPartialModels.MECHANICAL_PUMP_COG, state -> state.getValue(PumpBlock.FACING)));
            AllVisuals.visual(SlagworksCompat.INLINE_PUMP_BE.get(), RotatingVisual.shaftOnly());
            for (Block pump : List.of(SlagworksCompat.PUMP.get(), SlagworksCompat.INLINE_PUMP.get())) {
                TooltipModifier.REGISTRY.register(pump.asItem(), TooltipModifier.mapNull(KineticStats.create(pump.asItem())));
            }
        });
    }

    /** Slagworks draws the fluid in the sight glass and the pump's spinning cog; the plain pipes need no renderer. */
    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SlagworksCompat.GLASS_PIPE_BE.get(), TransparentStraightPipeRenderer::new);
        event.registerBlockEntityRenderer(SlagworksCompat.PUMP_BE.get(), PumpRenderer::new);
        event.registerBlockEntityRenderer(SlagworksCompat.INLINE_PUMP_BE.get(), InlinePumpRenderer::new);
    }
}
