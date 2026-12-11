package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.FenceGateBlock;

/** A chain-link gate: two mesh leaves on steel frames between posts. Opens like any fence gate (hand or redstone). */
public class ChainLinkGateBlock extends FenceGateBlock {
    public static final MapCodec<ChainLinkGateBlock> CODEC = simpleCodec(ChainLinkGateBlock::new);

    public ChainLinkGateBlock(Properties properties) {
        super(properties, SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE);
    }

    @Override
    @SuppressWarnings("unchecked")
    public MapCodec<FenceGateBlock> codec() {
        return (MapCodec<FenceGateBlock>) (MapCodec<?>) CODEC;
    }
}
