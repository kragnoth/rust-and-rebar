package com.kragnoth.rustandrebar.compat.create.client;

import com.kragnoth.rustandrebar.compat.create.RustedInlinePumpBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Turns Create's shaft through the inline pump, along its SHAFT axis; the housing hides its middle, so only the
 * ends show, spinning, where a drive shaft meets it. There's no Flywheel visual for this block entity type, so this
 * renderer draws it with or without Flywheel (Create's own kinetic renderer stands down when Flywheel is on).
 */
public class InlinePumpRenderer extends KineticBlockEntityRenderer<PumpBlockEntity> {
    public InlinePumpRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(PumpBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof RustedInlinePumpBlock)) {
            return;
        }
        BlockState shaft = shaft(state.getValue(RustedInlinePumpBlock.SHAFT));
        renderRotatingBuffer(be, CachedBuffers.block(KINETIC_BLOCK, shaft), ms, buffer.getBuffer(RenderType.solid()), light);
    }
}
