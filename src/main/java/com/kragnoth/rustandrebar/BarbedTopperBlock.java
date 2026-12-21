package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * The prison-style top of a fence: three barbed strands running along the fence, carried on an arm that leans out
 * at 45 degrees (FACING, away from whoever placed it). Strands run on unbroken from block to block; arms go on every
 * other block by themselves (ARM), and a wrench puts one on or takes one off. Anything reaching into it gets cut.
 */
public class BarbedTopperBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<BarbedTopperBlock> CODEC = simpleCodec(BarbedTopperBlock::new);
    public static final BooleanProperty ARM = BooleanProperty.create("arm");
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        // the strands lean out over the side FACING points to
        SHAPES.put(Direction.NORTH, Block.box(0, 0, 0, 16, 12, 9));
        SHAPES.put(Direction.SOUTH, Block.box(0, 0, 7, 16, 12, 16));
        SHAPES.put(Direction.WEST, Block.box(0, 0, 0, 9, 12, 16));
        SHAPES.put(Direction.EAST, Block.box(7, 0, 0, 16, 12, 16));
    }

    public BarbedTopperBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ARM, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ARM);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction facing = ctx.getHorizontalDirection();
        // an arm every other block: none if a neighbour along the fence already has one
        Direction along = facing.getClockWise();
        boolean arm = true;
        for (Direction d : new Direction[] {along, along.getOpposite()}) {
            BlockState n = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d));
            if (n.getBlock() instanceof BarbedTopperBlock && n.getValue(ARM)) {
                arm = false;
            }
        }
        return defaultBlockState().setValue(FACING, facing).setValue(ARM, arm);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(ARM), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects,
            boolean isPrecise) {
        if (!level.isClientSide() && entity instanceof LivingEntity living) {
            living.hurt(level.damageSources().cactus(), 1.0F);
        }
    }
}
