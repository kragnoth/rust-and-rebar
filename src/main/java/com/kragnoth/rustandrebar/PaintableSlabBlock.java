package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A slab that takes a coat of paint ({@link Paint}); a double slab is painted as one. */
public class PaintableSlabBlock extends SlabBlock {
    public static final MapCodec<PaintableSlabBlock> CODEC = simpleCodec(PaintableSlabBlock::new);

    public PaintableSlabBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends SlabBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }
}
