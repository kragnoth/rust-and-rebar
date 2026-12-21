package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Chain-link fence: joins like iron bars, and also runs up to the side of a chain-link gate. */
public class ChainLinkFenceBlock extends IronBarsBlock {
    public static final MapCodec<ChainLinkFenceBlock> CODEC = simpleCodec(ChainLinkFenceBlock::new);

    public ChainLinkFenceBlock(Properties properties) {
        super(properties);
    }

    @Override
    @SuppressWarnings("unchecked")
    public MapCodec<IronBarsBlock> codec() {
        return (MapCodec<IronBarsBlock>) (MapCodec<?>) CODEC;
    }

    /** A gate across the way we're looking (its hinge posts face us). */
    private static boolean gateBeside(BlockState other, Direction towards) {
        return other.getBlock() instanceof ChainLinkGateBlock && other.getValue(FenceGateBlock.FACING).getAxis() != towards.getAxis();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        if (state == null) {
            return null;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (gateBeside(ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d)), d)) {
                state = state.setValue(PROPERTY_BY_DIRECTION.get(d), true);
            }
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        BlockState out = super.updateShape(state, level, ticks, pos, dir, neighborPos, neighbor, random);
        if (dir.getAxis().isHorizontal() && gateBeside(neighbor, dir)) {
            out = out.setValue(PROPERTY_BY_DIRECTION.get(dir), true);
        }
        return out;
    }
}
