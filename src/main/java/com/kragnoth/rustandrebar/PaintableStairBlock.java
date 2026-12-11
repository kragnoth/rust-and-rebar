package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Stairs that take a coat of paint ({@link Paint}). */
public class PaintableStairBlock extends StairBlock {
    public static final MapCodec<PaintableStairBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.fieldOf("base_state").forGetter(b -> b.baseState),
            propertiesCodec()).apply(i, PaintableStairBlock::new));

    public PaintableStairBlock(BlockState base, Properties properties) {
        super(base, properties);
    }

    @Override
    public MapCodec<? extends StairBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }
}
