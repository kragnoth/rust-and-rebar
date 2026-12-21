package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A container door leaf, a block wide, with its two locking rods. Stack them for the height of the container and
 * set them side by side for its width (each block is one leaf). The lowest door block in a stack carries the rod
 * handles and the bottom cam keepers, the highest the top keepers: BOTTOM and TOP follow the door blocks above and
 * below (same finish, facing the same way). FACING is the way the doors face, toward the player who placed them.
 */
public class ContainerDoorsBlock extends ContainerBlock {
    public static final MapCodec<ContainerDoorsBlock> CODEC = simpleCodec(p -> new ContainerDoorsBlock(p, "red"));
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BlockStateProperties.BOTTOM;

    public ContainerDoorsBlock(Properties properties, String finish) {
        super(properties, finish);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TOP, true).setValue(BOTTOM, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TOP, BOTTOM);
    }

    private boolean continues(BlockState self, BlockState other) {
        return other.getBlock() instanceof ContainerDoorsBlock && sameContainer(self, other) && other.getValue(FACING) == self.getValue(FACING);
    }

    private BlockState withEnds(BlockState state, LevelAccessor level, BlockPos pos) {
        return state.setValue(TOP, !continues(state, level.getBlockState(pos.above())))
                .setValue(BOTTOM, !continues(state, level.getBlockState(pos.below())));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return withEnds(defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (dir == Direction.UP) {
            return state.setValue(TOP, !continues(state, neighbor));
        }
        if (dir == Direction.DOWN) {
            return state.setValue(BOTTOM, !continues(state, neighbor));
        }
        return state;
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
