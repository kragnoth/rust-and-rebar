package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wooden pallets, up to four to a block. Placed on the floor they lie flat, deck boards running the way the player
 * faces, and more stack on top. Placed against the side of a block they stand on edge, leant on it (FACING points
 * away from it), and more lean in front; sneak-placing stands them with the deck boards across (TURNED). Either
 * way a pallet needs solid ground under it: it never floats, and drops if its floor goes. The wood (pine, grey,
 * stained) is picked by the block's position.
 */
public class PalletBlock extends Block {
    public static final MapCodec<PalletBlock> CODEC = simpleCodec(PalletBlock::new);
    public static final IntegerProperty COUNT = IntegerProperty.create("count", 1, 4);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");
    public static final BooleanProperty TURNED = BooleanProperty.create("turned");
    private static final VoxelShape[][] SHAPES = new VoxelShape[5][6];

    static {
        for (int n = 1; n <= 4; n++) {
            double t = 4 * n;
            SHAPES[n][Direction.UP.ordinal()] = Block.box(0, 0, 0, 16, t, 16);
            // upright: n pallets thick out from the back (the side opposite FACING)
            SHAPES[n][Direction.SOUTH.ordinal()] = Block.box(0, 0, 0, 16, 16, t);
            SHAPES[n][Direction.NORTH.ordinal()] = Block.box(0, 0, 16 - t, 16, 16, 16);
            SHAPES[n][Direction.EAST.ordinal()] = Block.box(0, 0, 0, t, 16, 16);
            SHAPES[n][Direction.WEST.ordinal()] = Block.box(16 - t, 0, 0, 16, 16, 16);
        }
    }

    public PalletBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(COUNT, 1).setValue(FACING, Direction.NORTH).setValue(UPRIGHT, false)
                .setValue(TURNED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COUNT, FACING, UPRIGHT, TURNED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState here = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (here.is(this)) {
            return here.setValue(COUNT, Math.min(4, here.getValue(COUNT) + 1));
        }
        Direction face = ctx.getClickedFace();
        BlockState state = face.getAxis().isHorizontal()
                ? defaultBlockState().setValue(UPRIGHT, true).setValue(FACING, face).setValue(TURNED, ctx.isSecondaryUseActive())
                : defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
        return state.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    /** Another pallet goes onto the pile: on top of flat ones, in front of standing ones. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
        if (!ctx.isSecondaryUseActive() && ctx.getItemInHand().is(asItem()) && state.getValue(COUNT) < 4) {
            if (!ctx.replacingClickedOnBlock()) {
                return true;
            }
            Direction face = ctx.getClickedFace();
            return state.getValue(UPRIGHT) ? face == state.getValue(FACING) : face == Direction.UP;
        }
        return super.canBeReplaced(state, ctx);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction key = state.getValue(UPRIGHT) ? state.getValue(FACING) : Direction.UP;
        return SHAPES[state.getValue(COUNT)][key.ordinal()];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
