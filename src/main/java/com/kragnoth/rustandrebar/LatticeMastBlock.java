package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A section of rusted lattice radio mast: four corner posts with cross-bracing. Only the posts are solid, so you
 * can step inside and climb it (it's in minecraft:climbable).
 */
public class LatticeMastBlock extends Block {
    public static final MapCodec<LatticeMastBlock> CODEC = simpleCodec(LatticeMastBlock::new);
    private static final VoxelShape POSTS = Shapes.or(Block.box(0, 0, 0, 2, 16, 2), Block.box(14, 0, 0, 16, 16, 2),
            Block.box(0, 0, 14, 2, 16, 16), Block.box(14, 0, 14, 16, 16, 16));

    public LatticeMastBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends LatticeMastBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return POSTS;
    }
}
