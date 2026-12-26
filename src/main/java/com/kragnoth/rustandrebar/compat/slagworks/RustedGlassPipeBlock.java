package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.GlassFluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.StraightPipeBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * The rusted sight-glass pipe: a straight rusted pipe with a worn, grimy glass window you can watch the fluid
 * through (Slagworks draws the fluid). Made by wrenching a straight rusted pipe; wrench it again to turn it back.
 */
public class RustedGlassPipeBlock extends GlassFluidPipeBlock {
    public static final MapCodec<RustedGlassPipeBlock> CODEC = simpleCodec(RustedGlassPipeBlock::new);

    public RustedGlassPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    /** What a wrench turns it back into; the encased forms, drops and item cost follow from it. */
    @Override
    public FluidPipeBlock getRegularPipe() {
        return SlagworksCompat.PIPE.get();
    }

    @Override
    public BlockEntityType<? extends StraightPipeBlockEntity> getBlockEntityType() {
        return SlagworksCompat.GLASS_PIPE_BE.get();
    }
}
