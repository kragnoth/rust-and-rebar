package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * Angle-iron bracing across a bay: an X of two angles bolted through a gusset where they cross, with gusset plates
 * in the corners, or a single diagonal either way. It stands in the middle plane of the block, where girder webs
 * are, so a row of it reads as bracing between columns. AXIS is the way the plane faces (Y lays it flat, as
 * floor or roof bracing); a wrench steps it through cross, rising and falling.
 */
public class BracingBlock extends Block {
    public static final MapCodec<BracingBlock> CODEC = simpleCodec(BracingBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final EnumProperty<Brace> BRACE = EnumProperty.create("brace", Brace.class);
    private static final VoxelShape X = Block.box(7, 0, 0, 9, 16, 16);
    private static final VoxelShape Y = Block.box(0, 7, 0, 16, 9, 16);
    private static final VoxelShape Z = Block.box(0, 0, 7, 16, 16, 9);

    public enum Brace implements StringRepresentable {
        CROSS("cross"), RISING("rising"), FALLING("falling");

        private final String name;

        Brace(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public BracingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(BRACE, Brace.CROSS));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, BRACE);
        builder.add(Paint.PROPERTY, Paint.COAT);
    }

    /** The plane faces the player (looking steeply up or down lays it flat). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(AXIS, ctx.getNearestLookingDirection().getAxis());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!stack.is(Tags.Items.TOOLS_WRENCH) || player.isSecondaryUseActive()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.cycle(BRACE), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.3F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction.Axis axis = state.getValue(AXIS);
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        BlockState out = quarter && axis != Direction.Axis.Y
                ? state.setValue(AXIS, axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
        // rising climbs to the east (facing z) or south (facing x), and flat runs from south-west to north-east (see the
        // model): whether it still does depends on the turn
        boolean flip = switch (rotation) {
            case NONE -> false;
            case CLOCKWISE_90 -> axis != Direction.Axis.Z;
            case COUNTERCLOCKWISE_90 -> axis != Direction.Axis.X;
            case CLOCKWISE_180 -> axis != Direction.Axis.Y;
        };
        return flip ? otherDiagonal(out) : out;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction.Axis axis = state.getValue(AXIS);
        boolean flip = switch (mirror) {
            case NONE -> false;
            case LEFT_RIGHT -> axis != Direction.Axis.Z; // north and south change places
            case FRONT_BACK -> axis != Direction.Axis.X; // east and west do
        };
        return flip ? otherDiagonal(state) : state;
    }

    private static BlockState otherDiagonal(BlockState state) {
        return switch (state.getValue(BRACE)) {
            case CROSS -> state;
            case RISING -> state.setValue(BRACE, Brace.FALLING);
            case FALLING -> state.setValue(BRACE, Brace.RISING);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(AXIS)) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }
}
