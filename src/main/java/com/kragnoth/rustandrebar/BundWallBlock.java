package com.kragnoth.rustandrebar;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A bund wall: the low, thick concrete kerb round a tank farm that holds a spill in. Joins like a wall, but 12 px
 * thick and a little under a block high with a coping on top (taller where something sits on it), and low enough
 * to be a wall you climb over rather than a fence.
 */
public class BundWallBlock extends WallBlock {
    private static final Map<BlockState, VoxelShape> SHAPES = new HashMap<>();
    private static final double LOW = 14.5;

    public BundWallBlock(Properties properties) {
        super(properties);
    }

    private static EnumProperty<WallSide> side(Direction d) {
        return switch (d) {
            case NORTH -> NORTH_WALL;
            case SOUTH -> SOUTH_WALL;
            case EAST -> EAST_WALL;
            default -> WEST_WALL;
        };
    }

    private static VoxelShape make(BlockState state) {
        VoxelShape shape = state.getValue(UP) ? Block.box(2, 0, 2, 14, 16, 14) : Shapes.empty();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            WallSide side = state.getValue(side(d));
            if (side == WallSide.NONE) {
                continue;
            }
            double h = side == WallSide.TALL ? 16 : LOW;
            shape = Shapes.or(shape, switch (d) {
                case NORTH -> Block.box(2, 0, 0, 14, h, 8);
                case SOUTH -> Block.box(2, 0, 8, 14, h, 16);
                case WEST -> Block.box(0, 0, 2, 8, h, 14);
                default -> Block.box(8, 0, 2, 16, h, 14);
            });
        }
        return shape.isEmpty() ? Block.box(2, 0, 2, 14, 16, 14) : shape;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        synchronized (SHAPES) {
            return SHAPES.computeIfAbsent(state, BundWallBlock::make);
        }
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return getShape(state, level, pos, ctx);
    }
}
