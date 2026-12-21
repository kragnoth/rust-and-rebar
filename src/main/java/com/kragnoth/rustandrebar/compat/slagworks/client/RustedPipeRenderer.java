package com.kragnoth.rustandrebar.compat.slagworks.client;

import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The rusted (and encased) pipe: flanges, drain collars and junction box in rusted steel. */
public class RustedPipeRenderer extends FluidPipeRenderer {
    public RustedPipeRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void extractRenderState(FluidPipeBlockEntity be, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(be, state, partialTicks, camera, breaking);
        RustedPipeParts.extract(be, state.attachments);
    }
}
