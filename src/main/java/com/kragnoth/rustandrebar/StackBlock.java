package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Things that pile up in one block: placing another of the same on it adds one (as with sea pickles) up to MAX.
 * Gas cylinders stand side by side; pallets stack up {@code unit} pixels each. COUNT is shared by all of them
 * (1..8; each block only uses 1..its max). FACING turns the pile.
 */
public class StackBlock extends Block {
    public static final MapCodec<StackBlock> CODEC = simpleCodec(p -> new StackBlock(p, 4, 4, 1));
    public static final IntegerProperty COUNT = IntegerProperty.create("count", 1, 8);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final int max;
    /** Pixels of height each one adds; 0 for a fixed height (gas cylinders standing side by side). */
    private final int unit;
    /** The pile's inset from the block's sides, in pixels. */
    private final int inset;
    private final VoxelShape[] shapes;

    public StackBlock(Properties properties, int max, int unit, int inset) {
        super(properties);
        this.max = max;
        this.unit = unit;
        this.inset = inset;
        this.shapes = new VoxelShape[max + 1];
        for (int n = 1; n <= max; n++) {
            double h = unit == 0 ? 15 : Math.min(16, n * unit);
            shapes[n] = Block.box(inset, 0, inset, 16 - inset, h, 16 - inset);
        }
        registerDefaultState(stateDefinition.any().setValue(COUNT, 1).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COUNT, FACING);
    }

    public int max() {
        return max;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState here = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (here.is(this)) {
            return here.setValue(COUNT, Math.min(max, here.getValue(COUNT) + 1));
        }
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
        if (!ctx.isSecondaryUseActive() && ctx.getItemInHand().is(asItem()) && state.getValue(COUNT) < max) {
            // a stack only grows from on top; cylinders from any side
            return unit == 0 || !ctx.replacingClickedOnBlock() || ctx.getClickedFace() == Direction.UP;
        }
        return super.canBeReplaced(state, ctx);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapes[Math.min(max, state.getValue(COUNT))];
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
