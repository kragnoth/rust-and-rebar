package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wall that takes a coat of paint ({@link Paint}). WallBlock works its shapes out once, for the states reachable from
 * its default state, so every paint looks its shape up as the unpainted state (paint doesn't change the shape).
 */
public class PaintableWallBlock extends WallBlock {
    public static final MapCodec<PaintableWallBlock> CODEC = simpleCodec(PaintableWallBlock::new);

    public PaintableWallBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<WallBlock> codec() {
        return (MapCodec<WallBlock>) (MapCodec<?>) CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return super.getShape(state.setValue(Paint.PROPERTY, Paint.NONE).setValue(Paint.COAT, Paint.Coat.WEATHERED), level, pos, ctx);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return super.getCollisionShape(state.setValue(Paint.PROPERTY, Paint.NONE).setValue(Paint.COAT, Paint.Coat.WEATHERED), level, pos, ctx);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }
}
