package com.kragnoth.rustandrebar.compat.create.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.rustandrebar.client.ClientEvents;
import com.kragnoth.rustandrebar.compat.create.CreateCompat;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Client side of the Create blocks: our pipe pieces, wrapped in before the big-texture wrapper goes on. */
public final class CreateClient {
    private static final Set<String> PIPES = Set.of("rusted_fluid_pipe", "rusted_glass_fluid_pipe", "concrete_encased_fluid_pipe", "rusted_casing_encased_fluid_pipe",
            "rusted_mechanical_pump", "rusted_inline_pump");

    private CreateClient() {}

    public static void init(IEventBus modBus) {
        ClientEvents.CASING_BLOCKS.addAll(Set.of("rusted_casing_encased_fluid_pipe", "rusted_encased_shaft", "rusted_encased_cogwheel",
                "rusted_encased_large_cogwheel"));
        modBus.addListener(CreateClient::registerPartials);
        modBus.addListener(EventPriority.HIGH, CreateClient::wrap);
        modBus.addListener(CreateClient::renderers);
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CreateCompat.INLINE_PUMP_BE.get(), InlinePumpRenderer::new);
    }

    private static void registerPartials(ModelEvent.RegisterAdditional event) {
        RustedPipeModel.partials().forEach(event::register);
    }

    private static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        RustedPipeModel.bind(models::get);
        for (Map.Entry<ModelResourceLocation, BakedModel> e : models.entrySet()) {
            ModelResourceLocation key = e.getKey();
            // block states only: the item models have no pipe around them
            if (RustAndRebar.MODID.equals(key.id().getNamespace()) && PIPES.contains(key.id().getPath()) && !"inventory".equals(key.variant())) {
                e.setValue(new RustedPipeModel(e.getValue()));
            }
        }
    }
}
