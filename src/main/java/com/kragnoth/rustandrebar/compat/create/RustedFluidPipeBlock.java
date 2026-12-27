package com.kragnoth.rustandrebar.compat.create;

import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.content.fluids.pipes.GlassFluidPipeBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * A rusted Create fluid pipe. It is a real Create pipe (Create recognises pipes by type), so it carries fluid,
 * joins Create's own pipes and works with pumps, tanks and machines. Only the look differs, and what it converts to: its
 * own sight-glass pipe, and the encased pipes registered for it in {@link CreateCompat}.
 */
public class RustedFluidPipeBlock extends FluidPipeBlock {
    public static final MapCodec<RustedFluidPipeBlock> CODEC = simpleCodec(RustedFluidPipeBlock::new);

    public RustedFluidPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() {
        return CODEC;
    }

    /** A wrench on a straight run makes the rusted sight-glass pipe. */
    @Override
    public GlassFluidPipeBlock getGlassPipe() {
        return CreateCompat.GLASS_PIPE.get();
    }

    @Override
    public BlockEntityType<? extends FluidPipeBlockEntity> getBlockEntityType() {
        return CreateCompat.PIPE_BE.get();
    }
}
