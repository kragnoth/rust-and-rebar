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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * A smaller rusted I-beam (6-wide flanges, 10 deep) for floor beams and joists. Lying down its top flange is
 * flush with the block top, like a girder's, so floors sit level across both; LOW drops it flush with the bottom.
 *
 * <p>Each end looks at the block it runs into. If that block shows it a web (a girder or beam running across it,
 * or an upright column), the beam reaches in to the web, its flanges cut back clear of the other piece's flanges,
 * and bolted clip plates hold it on. That is all in the model (see make_data.py); here we just work out what
 * each end meets.
 */
public class BeamBlock extends RotatedPillarBlock {
    public static final MapCodec<BeamBlock> CODEC = simpleCodec(BeamBlock::new);
    public static final BooleanProperty LOW = BooleanProperty.create("low");
    /** What the end toward negative (west or north) and positive (east or south) meets. */
    public static final EnumProperty<End> NEG = EnumProperty.create("neg", End.class);
    public static final EnumProperty<End> POS = EnumProperty.create("pos", End.class);
    private static final Map<BlockState, VoxelShape> SHAPE_CACHE = new HashMap<>();

    public enum End implements StringRepresentable {
        NONE("none"),
        /** An upright girder or beam whose web faces this end: nothing in the way top to bottom. */
        COLUMN("column"),
        /** A lying girder running across, flanges top and bottom. */
        GIRDER("girder"),
        /** A lying beam running across, top-flush or bottom-flush. */
        BEAM_HIGH("beam_high"),
        BEAM_LOW("beam_low");

        private final String name;

        End(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public BeamBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.X).setValue(LOW, false).setValue(NEG, End.NONE).setValue(POS, End.NONE));
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LOW, NEG, POS);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }

    /** The axis a web faces along: across the beam, sideways (webs stand upright on lying girders and beams). */
    private static Direction.Axis webNormal(Direction.Axis beam, Direction.Axis flanges) {
        for (Direction.Axis a : Direction.Axis.values()) {
            if (a != beam && a != flanges) {
                return a;
            }
        }
        return beam;
    }

    /** What a lying beam along {@code axis} meets in the block at {@code at}. */
    static End endFor(BlockState other, Direction.Axis axis) {
        if (axis == Direction.Axis.Y) {
            return End.NONE;
        }
        if (other.getBlock() instanceof GirderBlock) {
            Direction.Axis gAxis = other.getValue(GirderBlock.AXIS);
            Direction.Axis f = GirderBlock.flangeAxis(gAxis, other.getValue(GirderBlock.TURNED));
            if (webNormal(gAxis, f) != axis) {
                return End.NONE;
            }
            return gAxis == Direction.Axis.Y ? End.COLUMN : f == Direction.Axis.Y ? End.GIRDER : End.NONE;
        }
        if (other.getBlock() instanceof BeamBlock) {
            Direction.Axis bAxis = other.getValue(AXIS);
            if (bAxis == Direction.Axis.Y) {
                // an upright beam has its flanges north and south: its web faces east-west
                return axis == Direction.Axis.X ? End.COLUMN : End.NONE;
            }
            if (bAxis == axis) {
                return End.NONE;
            }
            return other.getValue(LOW) ? End.BEAM_LOW : End.BEAM_HIGH;
        }
        return End.NONE;
    }

    private static BlockState withEnds(BlockState state, LevelAccessor level, BlockPos pos) {
        Direction.Axis axis = state.getValue(AXIS);
        if (axis == Direction.Axis.Y) {
            return state.setValue(NEG, End.NONE).setValue(POS, End.NONE);
        }
        Direction neg = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE);
        return state.setValue(NEG, endFor(level.getBlockState(pos.relative(neg)), axis))
                .setValue(POS, endFor(level.getBlockState(pos.relative(neg.getOpposite())), axis));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        if (state == null) {
            return null;
        }
        // placed against the lower half of a block's side (or under a block), it hangs low
        Direction face = ctx.getClickedFace();
        double y = ctx.getClickLocation().y - ctx.getClickedPos().getY();
        boolean low = face == Direction.UP ? false : face == Direction.DOWN || y < 0.5;
        if (state.getValue(AXIS) == Direction.Axis.Y) {
            low = false;
        }
        return withEnds(state.setValue(LOW, low), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        Direction.Axis axis = state.getValue(AXIS);
        if (axis == Direction.Axis.Y || dir.getAxis() != axis) {
            return state;
        }
        return state.setValue(dir.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? NEG : POS, endFor(neighbor, axis));
    }

    /** A wrench (c:tools/wrench) moves a lying beam between top-flush and bottom-flush. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive() || state.getValue(AXIS) == Direction.Axis.Y) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(LOW), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.9F + level.getRandom().nextFloat() * 0.3F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = super.rotate(state, rotation);
        Direction.Axis axis = state.getValue(AXIS);
        if (axis == Direction.Axis.Y) {
            return out;
        }
        // turning can move the negative end to the positive side
        boolean swapEnds = switch (rotation) {
            case CLOCKWISE_180 -> true;
            case CLOCKWISE_90 -> axis == Direction.Axis.Z; // north end becomes the east end
            case COUNTERCLOCKWISE_90 -> axis == Direction.Axis.X; // west end becomes the south end
            default -> false;
        };
        return swapEnds ? out.setValue(NEG, state.getValue(POS)).setValue(POS, state.getValue(NEG)) : out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        BlockState key = state.setValue(NEG, End.NONE).setValue(POS, End.NONE);
        synchronized (SHAPE_CACHE) {
            return SHAPE_CACHE.computeIfAbsent(key, BeamBlock::makeShape);
        }
    }

    /** The beam inside its own block (the reach into a neighbour is left out of the hitbox). */
    private static VoxelShape makeShape(BlockState state) {
        Direction.Axis axis = state.getValue(AXIS);
        if (axis == Direction.Axis.Y) {
            return Shapes.or(Block.box(5, 0, 3, 11, 16, 5), Block.box(5, 0, 11, 11, 16, 13), Block.box(7, 0, 5, 9, 16, 11));
        }
        double base = state.getValue(LOW) ? 0 : 6;
        boolean x = axis == Direction.Axis.X;
        VoxelShape bottom = x ? Block.box(0, base, 5, 16, base + 2, 11) : Block.box(5, base, 0, 11, base + 2, 16);
        VoxelShape top = x ? Block.box(0, base + 8, 5, 16, base + 10, 11) : Block.box(5, base + 8, 0, 11, base + 10, 16);
        VoxelShape web = x ? Block.box(0, base + 2, 7, 16, base + 8, 9) : Block.box(7, base + 2, 0, 9, base + 8, 16);
        return Shapes.or(bottom, top, web);
    }
}
