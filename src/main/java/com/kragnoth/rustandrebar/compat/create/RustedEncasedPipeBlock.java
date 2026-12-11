package com.kragnoth.rustandrebar.compat.create;

import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;

/**
 * A rusted pipe run through a block of its casing (weathered concrete or rusted casing), with a flanged pipe mouth
 * on every side the pipe leaves by. Right-click a rusted pipe with the casing to encase it; wrench it to break the
 * casing away again (the casing isn't given back, as with Create's casings).
 */
public class RustedEncasedPipeBlock extends EncasedPipeBlock {
    public RustedEncasedPipeBlock(Properties properties, Supplier<Block> casing) {
        super(properties, casing);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (world.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        world.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        FluidPipeBlock pipe = CreateCompat.PIPE.get();
        BlockState equivalent = transferSixWayProperties(state, pipe.defaultBlockState());
        Direction first = Direction.UP;
        for (Direction d : Direction.values()) {
            if (state.getValue(FACING_TO_PROPERTY_MAP.get(d))) {
                first = d;
                break;
            }
        }
        FluidTransportBehaviour.cacheFlows(world, pos);
        world.setBlockAndUpdate(pos, pipe.updateBlockState(equivalent, first, null, world, pos));
        FluidTransportBehaviour.loadFlows(world, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(CreateCompat.PIPE.get());
    }
}
