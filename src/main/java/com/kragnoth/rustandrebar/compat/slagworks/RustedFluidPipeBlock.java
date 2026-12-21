package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.slagworks.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.kragnoth.slagworks.content.fluids.FluidPropagator;
import com.kragnoth.slagworks.content.fluids.FluidTransportBehaviour;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pipes.GlassFluidPipeBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * A rusted Slagworks fluid pipe. It is a real Slagworks pipe (Slagworks recognises pipes by type), so it carries fluid,
 * joins Slagworks's own pipes and works with pumps, tanks and machines. Only the look and the conversions differ: a
 * wrench on a straight run turns it into the rusted sight-glass pipe, and weathered concrete encases it in the
 * concrete-encased pipe (both in this package), never Slagworks's copper ones.
 */
public class RustedFluidPipeBlock extends FluidPipeBlock {
    public static final MapCodec<RustedFluidPipeBlock> CODEC = simpleCodec(RustedFluidPipeBlock::new);

    public RustedFluidPipeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() {
        return CODEC;
    }

    /** As Slagworks's pipe, but straight runs become the rusted sight-glass pipe. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (BracketedBlockEntityBehaviour.tryRemoveBracket(context)) {
            return InteractionResult.SUCCESS;
        }
        Level world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        Axis axis = FluidPropagator.getStraightPipeAxis(state);
        if (axis == null) {
            Vec3 click = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            double closest = Double.MAX_VALUE;
            Direction best = Direction.UP;
            for (Direction d : Direction.values()) {
                if (clickedFace.getAxis() == d.getAxis()) {
                    continue;
                }
                double dist = Vec3.atCenterOf(d.getUnitVec3i()).distanceToSqr(click);
                if (dist < closest) {
                    closest = dist;
                    best = d;
                }
            }
            axis = best.getAxis();
        }
        if (clickedFace.getAxis() == axis) {
            return InteractionResult.PASS;
        }
        if (!world.isClientSide()) {
            FluidTransportBehaviour.cacheFlows(world, pos);
            world.setBlockAndUpdate(pos, SlagworksCompat.GLASS_PIPE.get().defaultBlockState()
                    .setValue(GlassFluidPipeBlock.AXIS, axis)
                    .setValue(BlockStateProperties.WATERLOGGED, state.getValue(BlockStateProperties.WATERLOGGED)));
            FluidTransportBehaviour.loadFlows(world, pos);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntityType<? extends FluidPipeBlockEntity> getBlockEntityType() {
        return SlagworksCompat.PIPE_BE.get();
    }
}
