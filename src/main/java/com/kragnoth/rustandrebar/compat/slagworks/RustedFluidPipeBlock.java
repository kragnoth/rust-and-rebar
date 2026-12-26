package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pipes.GlassFluidPipeBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * A rusted Slagworks fluid pipe. It is a real Slagworks pipe (Slagworks recognises pipes by type), so it carries fluid,
 * joins Slagworks's own pipes and works with pumps, tanks and machines. Only the look differs, and what it converts to: its
 * own sight-glass pipe, and the encased pipes registered for it in {@link SlagworksCompat}.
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
        return SlagworksCompat.GLASS_PIPE.get();
    }

    @Override
    public BlockEntityType<? extends FluidPipeBlockEntity> getBlockEntityType() {
        return SlagworksCompat.PIPE_BE.get();
    }
}
