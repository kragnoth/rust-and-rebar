package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A thin walkway plate (the catwalk) that takes a coat of paint ({@link Paint}). */
public class PaintableThinFloorBlock extends ThinFloorBlock {
    public static final MapCodec<PaintableThinFloorBlock> CODEC = simpleCodec(PaintableThinFloorBlock::new);

    public PaintableThinFloorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Paint.PROPERTY, Paint.COAT);
    }
}
