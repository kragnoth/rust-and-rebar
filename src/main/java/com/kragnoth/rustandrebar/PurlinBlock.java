package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * A rolled steel channel (C-section) purlin, lying along AXIS: the light member that runs across the beams of a
 * roof and carries the corrugated sheet. Top-flush by default, so a sheet laid on the block above sits right on
 * it; LOW drops it to the bottom of the block, resting on whatever is below. FLIPPED turns the channel's open
 * side the other way. Placed on top of a block it sits low; a wrench on its end flips it, on its side moves it
 * between high and low.
 */
public class PurlinBlock extends Block {
    public static final MapCodec<PurlinBlock> CODEC = simpleCodec(PurlinBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty LOW = BeamBlock.LOW;
    public static final BooleanProperty FLIPPED = BooleanProperty.create("flipped");
    private static final Map<BlockState, VoxelShape> SHAPES = new HashMap<>();

    public PurlinBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LOW, false).setValue(FLIPPED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, LOW, FLIPPED);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        double y = ctx.getClickLocation().y - ctx.getClickedPos().getY();
        boolean low = face == Direction.UP || (face != Direction.DOWN && y < 0.5);
        // it runs the way the player looks, unless placed against a block's side: then it runs out from that side
        Direction.Axis axis = face.getAxis().isHorizontal() ? face.getAxis() : ctx.getHorizontalDirection().getAxis();
        return defaultBlockState().setValue(AXIS, axis).setValue(LOW, low);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            boolean end = hit.getDirection().getAxis() == state.getValue(AXIS);
            level.setBlock(pos, state.cycle(end ? FLIPPED : LOW), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.3F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = state;
        if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90) {
            Direction.Axis axis = state.getValue(AXIS);
            out = out.setValue(AXIS, axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            // the open side is +z along x and -x along z (see the model): which way it ends up depends on the turn
            boolean flip = rotation == Rotation.CLOCKWISE_90 ? axis == Direction.Axis.Z : axis == Direction.Axis.X;
            if (flip) {
                out = out.cycle(FLIPPED);
            }
        } else if (rotation == Rotation.CLOCKWISE_180) {
            out = out.cycle(FLIPPED);
        }
        return out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        // the open side is north or south along x, east or west along z
        boolean flip = mirror == (state.getValue(AXIS) == Direction.Axis.X ? Mirror.LEFT_RIGHT : Mirror.FRONT_BACK);
        return flip ? state.cycle(FLIPPED) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        synchronized (SHAPES) {
            return SHAPES.computeIfAbsent(state, PurlinBlock::makeShape);
        }
    }

    /** Built along X opening toward +z (web z 5.5-7, flanges out to z 10.5), as the model is; turned to match. */
    private static VoxelShape makeShape(BlockState state) {
        double b = state.getValue(LOW) ? 0 : 10;
        double[][] boxes = {{0, b, 5.5, 16, b + 6, 7}, {0, b, 7, 16, b + 1, 10.5}, {0, b + 5, 7, 16, b + 6, 10.5}};
        VoxelShape out = Shapes.empty();
        boolean flip = state.getValue(FLIPPED);
        boolean alongZ = state.getValue(AXIS) == Direction.Axis.Z;
        for (double[] bx : boxes) {
            double z1 = bx[2], z2 = bx[5];
            if (flip) {
                z1 = 16 - bx[5];
                z2 = 16 - bx[2];
            }
            // along Z the model is the X build turned a quarter (y: 90): x' = 16 - z, z' = x
            out = Shapes.or(out, alongZ ? Block.box(16 - z2, bx[1], bx[0], 16 - z1, bx[4], bx[3]) : Block.box(bx[0], bx[1], z1, bx[3], bx[4], z2));
        }
        return out;
    }
}
