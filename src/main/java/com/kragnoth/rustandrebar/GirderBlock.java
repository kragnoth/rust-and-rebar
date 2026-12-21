package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * A rusted I-beam: two flanges and a web, running along its axis like a log.
 *
 * <p>TURNED rolls it a quarter turn about its length. Untouched, an upright girder has its flanges north and south
 * and a lying one has them top and bottom (a beam carrying a floor); turned, the flanges face the other way (a
 * lying girder then has its web flat). Right-click a face with a wrench (anything tagged c:tools/wrench, such
 * as Create's) to turn the girder a quarter turn about that face's axis, the way Create's own blocks turn.
 *
 * <p>A lying, upright-web girder also frames into what its ends meet (NEG and POS): another girder's web (both
 * flanges cut back, since they're the same depth, bolted clip plates), an upright column's web (it slides in
 * between the column's flanges) or a column's flange (a bolted end plate). The joints are drawn by the model.
 */
public class GirderBlock extends RotatedPillarBlock {
    public static final MapCodec<GirderBlock> CODEC = simpleCodec(GirderBlock::new);
    public static final BooleanProperty TURNED = BooleanProperty.create("turned");
    public static final EnumProperty<End> NEG = EnumProperty.create("neg", End.class);
    public static final EnumProperty<End> POS = EnumProperty.create("pos", End.class);

    public enum End implements StringRepresentable {
        NONE("none"),
        /** A lying girder running across, its web facing this end. */
        GIRDER("girder"),
        /** An upright girder with its web facing this end. */
        COLUMN("column"),
        /** An upright girder with a flange facing this end. */
        FLANGE("flange");

        private final String name;

        End(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }
    private static final Map<BlockState, VoxelShape> SHAPE_CACHE = new HashMap<>();

    public GirderBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Y).setValue(TURNED, false).setValue(NEG, End.NONE).setValue(POS, End.NONE));
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TURNED, NEG, POS);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }

    /** Which axis the flanges face along: the beam's "up" across its section. */
    public static Direction.Axis flangeAxis(Direction.Axis beam, boolean turned) {
        if (beam == Direction.Axis.Y) {
            return turned ? Direction.Axis.X : Direction.Axis.Z;
        }
        if (!turned) {
            return Direction.Axis.Y;
        }
        return beam == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    private static Direction.Axis third(Direction.Axis a, Direction.Axis b) {
        for (Direction.Axis c : Direction.Axis.values()) {
            if (c != a && c != b) {
                return c;
            }
        }
        return a;
    }

    /** An axis after a quarter turn about {@code around}: that axis stays, the other two swap. */
    private static Direction.Axis turn(Direction.Axis a, Direction.Axis around) {
        return a == around ? a : third(a, around);
    }

    private static BlockState withAxes(BlockState state, Direction.Axis beam, Direction.Axis flanges) {
        return state.setValue(AXIS, beam).setValue(TURNED, flangeAxis(beam, false) != flanges);
    }

    /** The girder turned a quarter turn about {@code around}. */
    public static BlockState turned(BlockState state, Direction.Axis around) {
        Direction.Axis beam = state.getValue(AXIS);
        Direction.Axis flanges = flangeAxis(beam, state.getValue(TURNED));
        return withAxes(state, turn(beam, around), turn(flanges, around));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, withEnds(turned(state, hit.getDirection().getAxis()), level, pos), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.8F + level.getRandom().nextFloat() * 0.3F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        // structures and the like turn about Y
        BlockState out = state;
        int quarters = switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> 1;
            case CLOCKWISE_180 -> 2;
        };
        for (int i = 0; i < quarters; i++) {
            out = turned(out, Direction.Axis.Y);
        }
        // what each end meets doesn't change, but which end is "negative" can
        Direction.Axis axis = state.getValue(AXIS);
        boolean swapEnds = switch (rotation) {
            case CLOCKWISE_180 -> axis != Direction.Axis.Y;
            case CLOCKWISE_90 -> axis == Direction.Axis.Z; // north end becomes the east end
            case COUNTERCLOCKWISE_90 -> axis == Direction.Axis.X; // west end becomes the south end
            default -> false;
        };
        return swapEnds ? out.setValue(NEG, state.getValue(POS)).setValue(POS, state.getValue(NEG)) : out;
    }

    /** True for a girder whose ends can frame into things: lying down, web upright. */
    private static boolean framing(BlockState state) {
        return state.getValue(AXIS) != Direction.Axis.Y && !state.getValue(TURNED);
    }

    /** What a framing girder along {@code axis} meets in {@code other}. */
    static End endFor(BlockState other, Direction.Axis axis) {
        if (!(other.getBlock() instanceof GirderBlock)) {
            return End.NONE;
        }
        Direction.Axis oAxis = other.getValue(AXIS);
        Direction.Axis oFlanges = flangeAxis(oAxis, other.getValue(TURNED));
        if (oAxis == Direction.Axis.Y) {
            return oFlanges == axis ? End.FLANGE : End.COLUMN;
        }
        return oAxis != axis && oFlanges == Direction.Axis.Y ? End.GIRDER : End.NONE;
    }

    static BlockState withEnds(BlockState state, LevelAccessor level, BlockPos pos) {
        if (!framing(state)) {
            return state.setValue(NEG, End.NONE).setValue(POS, End.NONE);
        }
        Direction.Axis axis = state.getValue(AXIS);
        Direction neg = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE);
        return state.setValue(NEG, endFor(level.getBlockState(pos.relative(neg)), axis))
                .setValue(POS, endFor(level.getBlockState(pos.relative(neg.getOpposite())), axis));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        return state == null ? null : withEnds(state, ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (!framing(state) || dir.getAxis() != state.getValue(AXIS)) {
            return state;
        }
        return state.setValue(dir.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? NEG : POS, endFor(neighbor, state.getValue(AXIS)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        BlockState key = state.setValue(NEG, End.NONE).setValue(POS, End.NONE);
        synchronized (SHAPE_CACHE) {
            return SHAPE_CACHE.computeIfAbsent(key, GirderBlock::makeShape);
        }
    }

    /** Flanges 2 thick across the flange axis and 12 wide, a 2-thick web between, full length along the beam. */
    private static VoxelShape makeShape(BlockState state) {
        Direction.Axis beam = state.getValue(AXIS);
        Direction.Axis f = flangeAxis(beam, state.getValue(TURNED));
        Direction.Axis w = third(beam, f);
        return Shapes.or(box(beam, f, w, 0, 2, 2, 14), box(beam, f, w, 14, 16, 2, 14), box(beam, f, w, 2, 14, 7, 9));
    }

    private static VoxelShape box(Direction.Axis beam, Direction.Axis f, Direction.Axis w, double f1, double f2, double w1, double w2) {
        double[] lo = new double[3];
        double[] hi = new double[3];
        lo[beam.ordinal()] = 0;
        hi[beam.ordinal()] = 16;
        lo[f.ordinal()] = f1;
        hi[f.ordinal()] = f2;
        lo[w.ordinal()] = w1;
        hi[w.ordinal()] = w2;
        return Block.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
    }
}
