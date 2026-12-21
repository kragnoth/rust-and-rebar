package com.kragnoth.rustandrebar.compat.slagworks.client;

import com.kragnoth.rustandrebar.client.ClientEvents;
import com.kragnoth.rustandrebar.compat.slagworks.SlagworksCompat;
import java.util.Set;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of the Slagworks blocks: connected frames on the encased ones, and the pipe and pump renderers. */
public final class SlagworksClient {
    private SlagworksClient() {}

    public static void init(IEventBus modBus) {
        ClientEvents.CASING_BLOCKS.addAll(Set.of("rusted_casing_encased_fluid_pipe", "rusted_encased_shaft", "rusted_encased_cogwheel",
                "rusted_encased_large_cogwheel"));
        modBus.addListener(RustedPipeParts::register);
        modBus.addListener(SlagworksClient::renderers);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SlagworksCompat.PIPE_BE.get(), RustedPipeRenderer::new);
        event.registerBlockEntityRenderer(SlagworksCompat.ENCASED_PIPE_BE.get(), RustedPipeRenderer::new);
        event.registerBlockEntityRenderer(SlagworksCompat.GLASS_PIPE_BE.get(), RustedGlassPipeRenderer::new);
        event.registerBlockEntityRenderer(SlagworksCompat.PUMP_BE.get(), RustedPumpRenderer::new);
        event.registerBlockEntityRenderer(SlagworksCompat.INLINE_PUMP_BE.get(), InlinePumpRenderer::new);
    }
}
