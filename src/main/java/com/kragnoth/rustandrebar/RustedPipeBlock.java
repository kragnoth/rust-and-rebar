package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * A rusted pipe: a 6 px pipe with an arm toward each connected side, flanged where it meets the next block.
 *
 * <p>Placed, it reaches into the block you clicked and joins any pipes, valves or drums around it; a pipe with
 * only one arm gets the opposite one too, so it runs straight through. New pipes and drums placed next to it
 * join on, but nothing is ever taken away by itself: break a pipe out of a run and the neighbours keep their
 * open, broken ends. A wrench (c:tools/wrench) on a face adds or removes the arm on that side.
 */
public class RustedPipeBlock extends Block {
    public static final MapCodec<RustedPipeBlock> CODEC = simpleCodec(RustedPipeBlock::new);
    public static final Map<Direction, BooleanProperty> ARMS = PipeBlock.PROPERTY_BY_DIRECTION;
    private static final Map<BlockState, VoxelShape> SHAPE_CACHE = new HashMap<>();

    public RustedPipeBlock(Properties properties) {
        super(properties);
        BlockState def = stateDefinition.any();
        for (BooleanProperty p : ARMS.values()) {
            def = def.setValue(p, false);
        }
        registerDefaultState(def);
    }

    @Override
    protected MapCodec<? extends RustedPipeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        ARMS.values().forEach(builder::add);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }

    /** Pipes, valves and drums: things a pipe joins on to by itself. */
    public static boolean joins(BlockState other) {
        return other.getBlock() instanceof RustedPipeBlock || other.getBlock() instanceof DrumBlock || other.getBlock() instanceof TarDrumBlock;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = defaultBlockState();
        int arms = 0;
        Direction last = null;
        Direction into = ctx.getClickedFace().getOpposite();
        for (Direction d : Direction.values()) {
            if (d == into || joins(level.getBlockState(pos.relative(d)))) {
                state = state.setValue(ARMS.get(d), true);
                arms++;
                last = d;
            }
        }
        if (arms == 1) {
            state = state.setValue(ARMS.get(last.getOpposite()), true);
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return joins(neighbor) ? state.setValue(ARMS.get(dir), true) : state;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(ARMS.get(hit.getDirection())), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.1F + level.getRandom().nextFloat() * 0.2F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            out = out.setValue(ARMS.get(rotation.rotate(d)), state.getValue(ARMS.get(d)));
        }
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = state;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            out = out.setValue(ARMS.get(mirror.mirror(d)), state.getValue(ARMS.get(d)));
        }
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        synchronized (SHAPE_CACHE) {
            return SHAPE_CACHE.computeIfAbsent(state, RustedPipeBlock::makeShape);
        }
    }

    private static VoxelShape makeShape(BlockState state) {
        VoxelShape shape = Block.box(5, 5, 5, 11, 11, 11);
        for (Direction d : Direction.values()) {
            if (state.getValue(ARMS.get(d))) {
                double[] lo = {5, 5, 5};
                double[] hi = {11, 11, 11};
                int a = d.getAxis().ordinal();
                if (d.getAxisDirection() == Direction.AxisDirection.NEGATIVE) {
                    lo[a] = 0;
                } else {
                    hi[a] = 16;
                }
                shape = Shapes.or(shape, Block.box(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]));
            }
        }
        return shape;
    }
}
