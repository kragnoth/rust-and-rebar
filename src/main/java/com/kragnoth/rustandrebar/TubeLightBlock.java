package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * A fluorescent batten: an enamelled channel a block long with a bare tube under it, fixed to the face it's placed
 * on. Battens in a row run on into one long strip. On a ceiling or floor AXIS says which way it runs (along the
 * player's look); on a wall it runs across the wall. Right-click switches it; a wrench sets it FLICKERING, the
 * starter on its way out: the tube then stutters dark and back, now and then for a good while.
 */
public class TubeLightBlock extends Block {
    public static final MapCodec<TubeLightBlock> CODEC = simpleCodec(TubeLightBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty FLICKERING = BooleanProperty.create("flickering");
    /** A flickering tube in one of its dark moments. */
    public static final BooleanProperty DARK = BooleanProperty.create("dark");
    private static final Map<String, VoxelShape> SHAPES = new HashMap<>();

    public TubeLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN).setValue(AXIS, Direction.Axis.X).setValue(LIT, true)
                .setValue(FLICKERING, false).setValue(DARK, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AXIS, LIT, FLICKERING, DARK);
    }

    public static int light(BlockState state) {
        return !state.getValue(LIT) ? 0 : state.getValue(DARK) ? 2 : 14;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        Direction.Axis axis = face.getAxis().isHorizontal() ? (face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X)
                : ctx.getHorizontalDirection().getAxis();
        return defaultBlockState().setValue(FACING, face).setValue(AXIS, axis);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockState next = state.cycle(LIT).setValue(DARK, false);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, next.getValue(LIT) ? 0.9F : 0.7F);
            if (next.getValue(LIT) && next.getValue(FLICKERING)) {
                level.scheduleTick(pos, this, 4);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            BlockState next = state.cycle(FLICKERING).setValue(DARK, false);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4F, 1.4F);
            if (next.getValue(FLICKERING)) {
                level.scheduleTick(pos, this, 4);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The flicker: dark for a moment, then back; mostly short stutters, sometimes a long dead spell. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || !state.getValue(FLICKERING)) {
            return;
        }
        boolean dark = state.getValue(DARK);
        int next;
        if (dark) {
            next = random.nextInt(6) == 0 ? 60 + random.nextInt(200) : 2 + random.nextInt(8);
        } else {
            next = random.nextInt(3) == 0 ? 1 + random.nextInt(3) : 20 + random.nextInt(140);
        }
        level.setBlock(pos, state.setValue(DARK, !dark), Block.UPDATE_CLIENTS);
        if (dark) {
            level.playSound(null, pos, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.05F, 2.0F);
        }
        level.scheduleTick(pos, this, next);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (state.getValue(LIT) && state.getValue(FLICKERING) && !old.is(this)) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction f = state.getValue(FACING);
        boolean alongX = f.getAxis().isVertical() ? state.getValue(AXIS) == Direction.Axis.X : f.getAxis() == Direction.Axis.Z;
        String key = f.getName() + alongX;
        synchronized (SHAPES) {
            return SHAPES.computeIfAbsent(key, k -> makeShape(f, alongX));
        }
    }

    private static VoxelShape makeShape(Direction f, boolean alongX) {
        // 4 wide, 3 deep against the face, the full block long
        return switch (f) {
            case DOWN -> alongX ? Block.box(0, 13, 6, 16, 16, 10) : Block.box(6, 13, 0, 10, 16, 16);
            case UP -> alongX ? Block.box(0, 0, 6, 16, 3, 10) : Block.box(6, 0, 0, 10, 3, 16);
            case NORTH -> Block.box(0, 6, 13, 16, 10, 16);
            case SOUTH -> Block.box(0, 6, 0, 16, 10, 3);
            case EAST -> Block.box(0, 6, 0, 3, 10, 16);
            case WEST -> Block.box(13, 6, 0, 16, 10, 16);
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90) {
            out = out.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
        }
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
