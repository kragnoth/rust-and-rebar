package com.kragnoth.rustandrebar.compat.slagworks.client;

import com.kragnoth.slagworks.content.fluids.pump.PumpBlockEntity;
import com.kragnoth.slagworks.content.fluids.pump.PumpRenderer;
import com.kragnoth.slagworks.content.kinetics.base.KineticRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The rusted pump: Slagworks' spinning cog, our flanges. */
public class RustedPumpRenderer extends PumpRenderer {
    public RustedPumpRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void extractRenderState(PumpBlockEntity be, KineticRenderState state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(be, state, partialTicks, camera, breaking);
        if (state instanceof PumpRenderState pump) {
            RustedPipeParts.extract(be, pump.attachments);
        }
    }
}
