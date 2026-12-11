package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rusted rung ladder, or (caged) one with safety hoops round it. Climbs like a vanilla ladder; the cage is
 * solid on its three open sides, so you climb inside it and get in and out at the top and bottom.
 */
public class RustedLadderBlock extends LadderBlock {
    public static final MapCodec<RustedLadderBlock> CODEC = simpleCodec(p -> new RustedLadderBlock(p, false));
    public static final MapCodec<RustedLadderBlock> CAGED_CODEC = simpleCodec(p -> new RustedLadderBlock(p, true));
    private static final Map<Direction, VoxelShape> CAGE = new EnumMap<>(Direction.class);
    private final boolean caged;

    static {
        // built facing north (on the south wall), then turned
        for (Direction d : Direction.Plane.HORIZONTAL) {
            CAGE.put(d, Shapes.or(turn(d, 0, 0, 13, 16, 16, 16), turn(d, 0, 0, 0, 16, 16, 1), turn(d, 0, 0, 0, 1, 16, 13), turn(d, 15, 0, 0, 16, 16, 13)));
        }
    }

    /** A box given for a ladder facing north, turned to face {@code d}. */
    private static VoxelShape turn(Direction d, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (d) {
            case SOUTH -> Block.box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
            case WEST -> Block.box(z1, y1, 16 - x2, z2, y2, 16 - x1);
            case EAST -> Block.box(16 - z2, y1, x1, 16 - z1, y2, x2);
            default -> Block.box(x1, y1, z1, x2, y2, z2);
        };
    }

    public RustedLadderBlock(Properties properties, boolean caged) {
        super(properties);
        this.caged = caged;
    }

    @Override
    @SuppressWarnings("unchecked")
    public MapCodec<LadderBlock> codec() {
        return (MapCodec<LadderBlock>) (MapCodec<?>) (caged ? CAGED_CODEC : CODEC);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return caged ? CAGE.get(state.getValue(FACING)) : super.getShape(state, level, pos, ctx);
    }
}
