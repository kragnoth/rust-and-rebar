package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A sheet on a face (the corrugated sheet) that takes a coat of paint ({@link Paint}). */
public class PaintableSheetBlock extends SheetBlock {
    public static final MapCodec<PaintableSheetBlock> CODEC = simpleCodec(PaintableSheetBlock::new);

    public PaintableSheetBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }
}
