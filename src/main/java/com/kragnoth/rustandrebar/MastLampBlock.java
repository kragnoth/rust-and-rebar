package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The top of a lattice mast: a spike on an insulator, crowned with a red aircraft-warning lamp. */
public class MastLampBlock extends Block {
    public static final MapCodec<MastLampBlock> CODEC = simpleCodec(MastLampBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 1.5, 16), Block.box(6, 1.5, 6, 10, 15, 10));

    public MastLampBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends MastLampBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }
}
