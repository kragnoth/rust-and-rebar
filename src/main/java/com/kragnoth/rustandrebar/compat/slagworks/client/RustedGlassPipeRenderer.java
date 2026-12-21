package com.kragnoth.rustandrebar.compat.slagworks.client;

import com.kragnoth.slagworks.content.fluids.pipes.StraightPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pipes.TransparentStraightPipeRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The sight-glass pipe: Slagworks draws the fluid in it, we draw its flanges. */
public class RustedGlassPipeRenderer extends TransparentStraightPipeRenderer {
    public RustedGlassPipeRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void extractRenderState(StraightPipeBlockEntity be, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(be, state, partialTicks, camera, breaking);
        RustedPipeParts.extract(be, state.attachments);
    }
}
