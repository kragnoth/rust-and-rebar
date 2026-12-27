package com.kragnoth.rustandrebar.compat.create.client;

import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.content.fluids.pump.PumpRenderer;
import com.simibubi.create.content.kinetics.base.KineticRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Turns a shaft through the inline pump, along its shaft axis, in place of the pump's cog; the housing hides its
 * middle, so only the ends show, spinning, where a drive shaft meets it.
 */
public class InlinePumpRenderer extends PumpRenderer {
    public InlinePumpRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected BlockState getRenderedBlockState(PumpBlockEntity be) {
        return shaft(getRotationAxisOf(be));
    }

    @Override
    protected void extractModel(PumpBlockEntity be, KineticRenderState state) {
        super.extractModel(be, state);
        state.partial = null; // no cog
        state.renderBlockModel = true; // the shaft
    }
}
