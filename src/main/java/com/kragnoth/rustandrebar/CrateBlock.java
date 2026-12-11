package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A weathered crate. All the damage is in the model: each face is its own piece drawn from a list of looks
 * (slats missing, snapped, sprung loose; panels dented, rusted through, patched), picked by the block's place in
 * the world like the rebar concrete's breaks, so no two crates in a stack look alike. Wooden ones burn.
 */
public class CrateBlock extends Block {
    public static final MapCodec<CrateBlock> CODEC = simpleCodec(p -> new CrateBlock(p, false));
    private final boolean wooden;

    public CrateBlock(Properties properties, boolean wooden) {
        super(properties);
        this.wooden = wooden;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return wooden ? 20 : 0;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return wooden ? 5 : 0;
    }
}
