package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pump.PumpBlock;
import com.kragnoth.slagworks.content.fluids.pump.PumpBlockEntity;
import com.kragnoth.slagworks.content.kinetics.base.IRotate;
import com.kragnoth.slagworks.foundation.block.ProperWaterloggedBlock;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rusted inline pump, like a drill-driven hose pump: a round cast housing with the hose barbs out of two sides
 * (the flow, along FACING as with Slagworks's pump: it pulls from the back and pushes out of the front) and a plain
 * drive shaft straight through the middle, square to the flow (SHAFT). It takes rotation from a shaft or any
 * shafted block on either end of that, not from cogs. Underneath it is Slagworks's pump, so it pumps exactly like one.
 *
 * <p>A wrench on a barb end turns the shaft the other way round the housing; anywhere else it reverses the flow.
 */
public class RustedInlinePumpBlock extends PumpBlock {
    public static final EnumProperty<Axis> SHAFT = EnumProperty.create("shaft", Axis.class);
    private static final Map<BlockState, VoxelShape> SHAPES = new HashMap<>();

    public RustedInlinePumpBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(SHAFT, Axis.Z));
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SHAFT);
    }

    /** The other axis square to both {@code a} and {@code b}. */
    private static Axis third(Axis a, Axis b) {
        for (Axis c : Axis.values()) {
            if (c != a && c != b) {
                return c;
            }
        }
        return a;
    }

    /** A shaft axis square to the flow: {@code wanted} if it is, otherwise a sensible one. */
    private static Axis shaftFor(Axis flow, Axis wanted) {
        if (wanted != flow) {
            return wanted;
        }
        return flow == Axis.Y ? Axis.Z : third(flow, Axis.Y);
    }

    /**
     * The shaft axis the pump really uses. A wrench that cycles block state properties (or /setblock) can leave the
     * shaft along the flow, which placement never does; every reader goes through here so such a state behaves, and is
     * drawn (see dev/make_data.py), exactly like its folded twin instead of turning the shaft along the pipe.
     */
    private static Axis shaftOf(BlockState state) {
        return shaftFor(state.getValue(FACING).getAxis(), state.getValue(SHAFT));
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return shaftOf(state);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == shaftOf(state);
    }

    // a shaft, not a cog: nothing meshes with it from the side
    @Override
    public boolean isSmallCog() {
        return false;
    }

    @Override
    public boolean isLargeCog() {
        return false;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        boolean sneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();

        // a shaft already there to drive it
        Axis driven = null;
        for (Direction side : Direction.values()) {
            BlockState other = level.getBlockState(pos.relative(side));
            if (other.getBlock() instanceof IRotate rotate && rotate.hasShaftTowards(level, pos.relative(side), other, side.getOpposite())) {
                driven = driven == null || driven == side.getAxis() ? side.getAxis() : null;
            }
        }

        // the flow: toward the player's look (away from them unless sneaking), or along a pipe beside it
        Direction look = context.getNearestLookingDirection();
        Direction flow = sneaking ? look : look.getOpposite();
        if (!sneaking) {
            Direction best = null;
            double bestDistance = Double.MAX_VALUE;
            for (Direction d : Direction.values()) {
                if (driven != null && d.getAxis() == driven) {
                    continue;
                }
                BlockPos adj = pos.relative(d);
                if (!FluidPipeBlock.canConnectTo(level, adj, level.getBlockState(adj), d)) {
                    continue;
                }
                double distance = Vec3.atLowerCornerOf(d.getUnitVec3i()).distanceTo(Vec3.atLowerCornerOf(flow.getUnitVec3i()));
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    best = d;
                }
            }
            if (best != null) {
                flow = best;
            }
        }
        if (driven != null && flow.getAxis() == driven) {
            flow = Direction.fromAxisAndDirection(third(driven, context.getHorizontalDirection().getAxis()), flow.getAxisDirection());
        }

        // the shaft: onto the drive if there is one, else pointing at the player as you'd hold a drill pump
        Axis shaft = driven != null ? driven
                : shaftFor(flow.getAxis(), flow.getAxis() == Axis.Y ? context.getHorizontalDirection().getAxis() : third(flow.getAxis(), Axis.Y));
        BlockState state = defaultBlockState().setValue(FACING, flow).setValue(SHAFT, shaftFor(flow.getAxis(), shaft));
        return ProperWaterloggedBlock.withWater(level, state, pos);
    }

    /**
     * Heals a shaft that ended up along the flow. Other mods' wrenches (Supplementaries': it sets only FACING on any
     * block that has one, then asks every block to update from its neighbours) can turn the flow onto the shaft's
     * axis, which placement never produces. Folding it here puts the shaft back at a right angle the same way
     * placement would; {@link #shaftOf} and the blockstate cover the gap for anything that gets past this.
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader world, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        state = super.updateShape(state, world, ticks, pos, direction, neighbourPos, neighbourState, random);
        Axis shaft = shaftOf(state);
        return shaft == state.getValue(SHAFT) ? state : state.setValue(SHAFT, shaft);
    }

    /** Wrench: on a barb end, swing the shaft round to the other side; elsewhere, reverse the flow. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction targetedFace) {
        Axis flow = state.getValue(FACING).getAxis();
        if (targetedFace.getAxis() == flow) {
            return state.setValue(SHAFT, third(flow, shaftOf(state)));
        }
        return state.setValue(FACING, state.getValue(FACING).getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = super.rotate(state, rotation);
        Axis shaft = shaftOf(state);
        if (shaft != Axis.Y && (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90)) {
            out = out.setValue(SHAFT, shaft == Axis.X ? Axis.Z : Axis.X);
        }
        return out;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        BlockState key = state.setValue(BlockStateProperties.WATERLOGGED, false);
        synchronized (SHAPES) {
            return SHAPES.computeIfAbsent(key, RustedInlinePumpBlock::makeShape);
        }
    }

    /** The housing (12 across, 10 deep along the shaft) and the two barbs. */
    private static VoxelShape makeShape(BlockState state) {
        Axis flow = state.getValue(FACING).getAxis();
        // DO NOT REMOVE: this fold fixes a startup crash that has regressed before (see README, Developer notes).
        // The state definition holds every FACING x SHAFT pair, including ones where the shaft lies along the flow
        // (never placed, but Minecraft builds each state's shape cache at registry freeze), so fold those onto a real one.
        Axis shaft = shaftFor(flow, state.getValue(SHAFT));
        Axis across = third(flow, shaft);
        Map<Axis, double[]> housing = new EnumMap<>(Axis.class);
        housing.put(flow, new double[] {2, 14});
        housing.put(across, new double[] {2, 14});
        housing.put(shaft, new double[] {3, 13});
        Map<Axis, double[]> barbs = new EnumMap<>(Axis.class);
        barbs.put(flow, new double[] {0, 16});
        barbs.put(across, new double[] {4, 12});
        barbs.put(shaft, new double[] {4, 12});
        return Shapes.or(box(housing), box(barbs));
    }

    private static VoxelShape box(Map<Axis, double[]> r) {
        return Block.box(r.get(Axis.X)[0], r.get(Axis.Y)[0], r.get(Axis.Z)[0], r.get(Axis.X)[1], r.get(Axis.Y)[1], r.get(Axis.Z)[1]);
    }

    @Override
    public BlockEntityType<? extends PumpBlockEntity> getBlockEntityType() {
        return SlagworksCompat.INLINE_PUMP_BE.get();
    }
}
