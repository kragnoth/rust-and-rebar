package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * The foot of a girder column: a concrete plinth, a steel base plate held down by four anchor bolts, and the
 * start of the girder, which carries straight on into an upright girder above. TURNED matches the girder's own
 * (flanges north-south, or east-west when turned); it follows an upright girder set on top, and a wrench turns it.
 */
public class BasePlateBlock extends Block {
    public static final MapCodec<BasePlateBlock> CODEC = simpleCodec(BasePlateBlock::new);
    private static final VoxelShape PLINTH = Shapes.or(Block.box(1, 0, 1, 15, 9, 15), Block.box(0.5, 9, 0.5, 15.5, 10, 15.5));
    private static final VoxelShape SHAPE = Shapes.or(PLINTH, Block.box(2, 10, 0, 14, 16, 16));
    private static final VoxelShape SHAPE_TURNED = Shapes.or(PLINTH, Block.box(0, 10, 2, 16, 16, 14));

    public BasePlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GirderBlock.TURNED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GirderBlock.TURNED);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }

    /** The turn of an upright girder above, or null if there isn't one. */
    private static Boolean girderAbove(BlockState above) {
        if (above.getBlock() instanceof GirderBlock && above.getValue(GirderBlock.AXIS) == Direction.Axis.Y) {
            return above.getValue(GirderBlock.TURNED);
        }
        return null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Boolean above = girderAbove(ctx.getLevel().getBlockState(ctx.getClickedPos().above()));
        // otherwise the web faces the player, as a column put up in front of you would
        boolean turned = above != null ? above : ctx.getHorizontalDirection().getAxis() == Direction.Axis.Z;
        return defaultBlockState().setValue(GirderBlock.TURNED, turned);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (dir == Direction.UP) {
            Boolean above = girderAbove(neighbor);
            if (above != null) {
                return state.setValue(GirderBlock.TURNED, above);
            }
        }
        return state;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(GirderBlock.TURNED), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.8F + level.getRandom().nextFloat() * 0.3F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(GirderBlock.TURNED) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(GirderBlock.TURNED) ? SHAPE_TURNED : SHAPE;
    }
}
