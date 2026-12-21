package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A pipe with a hand wheel on a stem, turned toward whoever placed it. Joins like any pipe. */
public class RustedValveBlock extends RustedPipeBlock {
    public static final MapCodec<RustedValveBlock> CODEC = simpleCodec(RustedValveBlock::new);
    public static final EnumProperty<Direction> WHEEL = BlockStateProperties.FACING;

    public RustedValveBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(WHEEL, Direction.UP));
    }

    @Override
    protected MapCodec<? extends RustedValveBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WHEEL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        // the wheel faces the player, on a side the pipe doesn't run out of if there is one
        Direction want = ctx.getNearestLookingDirection().getOpposite();
        if (state.getValue(ARMS.get(want))) {
            for (Direction d : new Direction[] {Direction.UP, ctx.getHorizontalDirection().getOpposite(), Direction.DOWN}) {
                if (!state.getValue(ARMS.get(d))) {
                    want = d;
                    break;
                }
            }
        }
        return state.setValue(WHEEL, want);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return super.rotate(state, rotation).setValue(WHEEL, rotation.rotate(state.getValue(WHEEL)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return super.mirror(state, mirror).setValue(WHEEL, mirror.mirror(state.getValue(WHEEL)));
    }
}
