package com.kragnoth.rustandrebar.compat.create;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.GlassFluidPipeBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * A rusted Create fluid pipe. It is a real Create pipe (Create recognises pipes by type), so it carries fluid,
 * joins Create's own pipes and works with pumps, tanks and machines. Only the look and the conversions differ: a
 * wrench on a straight run turns it into the rusted sight-glass pipe, and weathered concrete encases it in the
 * concrete-encased pipe (both in this package), never Create's copper ones.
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

    /** As Create's pipe, but straight runs become the rusted sight-glass pipe. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (tryRemoveBracket(context)) {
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
                double dist = Vec3.atCenterOf(d.getNormal()).distanceToSqr(click);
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
        if (!world.isClientSide) {
            FluidTransportBehaviour.cacheFlows(world, pos);
            world.setBlockAndUpdate(pos, CreateCompat.GLASS_PIPE.get().defaultBlockState()
                    .setValue(GlassFluidPipeBlock.AXIS, axis)
                    .setValue(BlockStateProperties.WATERLOGGED, state.getValue(BlockStateProperties.WATERLOGGED)));
            FluidTransportBehaviour.loadFlows(world, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
