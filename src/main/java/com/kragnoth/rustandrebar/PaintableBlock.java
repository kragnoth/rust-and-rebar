package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A full block that takes a coat of paint ({@link Paint}); see {@link PaintbrushItem}. */
public class PaintableBlock extends Block {
    public static final MapCodec<PaintableBlock> CODEC = simpleCodec(PaintableBlock::new);

    public PaintableBlock(Properties properties) {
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
