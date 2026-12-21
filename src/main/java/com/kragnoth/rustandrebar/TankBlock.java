package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * One block of a tank raised by the Boilermaker's Wrench. KIND says which tank, X/Y/Z where in it this block sits
 * (each block shows its own slice of the whole tank's model). The fluid is in the controller, the block at
 * X=Y=Z=0; pipes, buckets, Jade and comparators reach it through any block.
 *
 * <p>A tank only comes down whole: an ordinary break is refused with a warning, a sneaking break dismantles it,
 * spilling the fluid and dropping every drum and girder it was built from at that spot. Explosions and
 * pistons can't take pieces out of it.
 */
public class TankBlock extends Block implements EntityBlock {
    public static final MapCodec<TankBlock> CODEC = simpleCodec(TankBlock::new);
    public static final EnumProperty<TankKind> KIND = EnumProperty.create("kind", TankKind.class);
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 4);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, 8);
    public static final IntegerProperty Z = IntegerProperty.create("z", 0, 4);
    private static final Map<BlockState, VoxelShape> SHAPES = new HashMap<>();
    /** Set while a tank is being raised or taken down, so its blocks don't take a half-built or half-gone one down too. */
    private static boolean busy;

    public TankBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KIND, TankKind.GROUND).setValue(X, 0).setValue(Y, 0).setValue(Z, 0));
    }

    @Override
    protected MapCodec<? extends TankBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND, X, Y, Z);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TankBlockEntity(pos, state);
    }

    // ---------------------------------------------------------------- the whole tank

    public static BlockPos origin(BlockPos pos, BlockState state) {
        return pos.offset(-state.getValue(X), -state.getValue(Y), -state.getValue(Z));
    }

    @Nullable
    public static DrumTank tankAt(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos origin = origin(pos, state);
        // a tank can straddle a chunk border: never load a chunk just to answer a pipe or a comparator
        if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(origin)) {
            return null;
        }
        return level.getBlockEntity(origin) instanceof TankBlockEntity be ? be.tank() : null;
    }

    /** True if {@code p} is a block of the tank built from {@code origin}. */
    private static boolean partOf(Level level, BlockPos p, BlockPos origin, TankKind kind) {
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof TankBlock && s.getValue(KIND) == kind && origin(p, s).equals(origin);
    }

    /** Set every block of a new tank, its corner at {@code origin}. */
    static void raise(Level level, BlockPos origin, TankKind kind) {
        busy = true;
        try {
            for (int y = 0; y < kind.height; y++) {
                for (int x = 0; x < kind.width; x++) {
                    for (int z = 0; z < kind.width; z++) {
                        BlockState part = RustAndRebar.TANK.get().defaultBlockState().setValue(KIND, kind).setValue(X, x).setValue(Y, y).setValue(Z, z);
                        level.setBlock(origin.offset(x, y, z), part, Block.UPDATE_ALL);
                    }
                }
            }
        } finally {
            busy = false;
        }
    }

    /** Remove every other block of the tank (without drops). */
    private static void removeRest(Level level, BlockPos pos, BlockState state) {
        TankKind kind = state.getValue(KIND);
        BlockPos origin = origin(pos, state);
        busy = true;
        try {
            for (int y = 0; y < kind.height; y++) {
                for (int x = 0; x < kind.width; x++) {
                    for (int z = 0; z < kind.width; z++) {
                        BlockPos p = origin.offset(x, y, z);
                        if (!p.equals(pos) && partOf(level, p, origin, kind)) {
                            level.removeBlock(p, false);
                        }
                    }
                }
            }
        } finally {
            busy = false;
        }
    }

    // ---------------------------------------------------------------- breaking

    private static Component warning(Level level, BlockPos pos, BlockState state) {
        DrumTank tank = tankAt(level, pos, state);
        FluidStack f = tank == null ? FluidStack.EMPTY : tank.getFluid();
        return (f.isEmpty() ? Component.translatable("message.rustandrebar.tank.dismantle")
                : Component.translatable("message.rustandrebar.tank.dismantle_fluid", DrumItem.buckets(f.getAmount()), f.getHoverName()))
                .withStyle(ChatFormatting.GOLD);
    }

    /** Only a sneaking player can break it at all. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return player.isShiftKeyDown() ? super.getDestroyProgress(state, player, level, pos) : 0.0F;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide() && !player.isShiftKeyDown()) {
            player.sendOverlayMessage(warning(level, pos, state));
        }
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean willHarvest,
            FluidState fluid) {
        if (!player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(warning(level, pos, state));
            }
            return false;
        }
        if (!level.isClientSide() && !player.isCreative()) {
            TankKind kind = state.getValue(KIND);
            dropAll(level, pos, new ItemStack(RustAndRebar.RUSTED_DRUM_ITEM.get(), kind.drums));
            if (kind.frames > 0) {
                dropAll(level, pos, new ItemStack(kind.frameItem(), kind.frames));
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, tool, willHarvest, fluid);
    }

    private static void dropAll(Level level, BlockPos pos, ItemStack stack) {
        while (!stack.isEmpty()) {
            popResource(level, pos, stack.split(stack.getMaxStackSize()));
        }
    }

    /** A block of the tank is gone (see {@link TankBlockEntity#preRemoveSideEffects}): so is the rest. */
    static void blockRemoved(Level level, BlockPos pos, BlockState state) {
        if (!busy) {
            removeRest(level, pos, state);
        }
    }

    /**
     * Commands take blocks out without telling the block entity, but the neighbours still hear of it: a block that
     * finds the one beside it in the tank missing takes the whole tank down.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block source, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, source, orientation, movedByPiston);
        if (level.isClientSide() || busy) {
            return;
        }
        TankKind kind = state.getValue(KIND);
        BlockPos origin = origin(pos, state);
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            BlockPos in = p.subtract(origin);
            boolean inside = in.getX() >= 0 && in.getX() < kind.width && in.getY() >= 0 && in.getY() < kind.height
                    && in.getZ() >= 0 && in.getZ() < kind.width;
            if (inside && level.hasChunkAt(p) && !partOf(level, p, origin, kind)) {
                level.removeBlock(pos, false); // and with it the rest
                return;
            }
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        return new ItemStack(RustAndRebar.RUSTED_DRUM_ITEM.get());
    }

    /** The water towers' ladder column, ground to roof. */
    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        TankKind kind = state.getValue(KIND);
        return kind.ladderX >= 0 && state.getValue(X) == kind.ladderX && state.getValue(Z) == kind.ladderZ;
    }

    // ---------------------------------------------------------------- fluids

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!DrumItem.movesFluid(stack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection(), null)
                ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** 0 empty, 1-15 by how full. */
    public static int signal(DrumTank tank) {
        if (tank.isEmpty()) {
            return 0;
        }
        return 1 + (int) (14L * tank.getFluidAmount() / Math.max(1, tank.getCapacity()));
    }

    /** Tell comparators around every block of the tank. */
    static void updateSignal(Level level, BlockPos controllerPos, BlockState controllerState) {
        TankKind kind = controllerState.getValue(KIND);
        for (int y = 0; y < kind.height; y++) {
            for (int x = 0; x < kind.width; x++) {
                for (int z = 0; z < kind.width; z++) {
                    level.updateNeighbourForOutputSignal(controllerPos.offset(x, y, z), controllerState.getBlock());
                }
            }
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        DrumTank tank = tankAt(level, pos, state);
        return tank == null ? 0 : signal(tank);
    }

    // ---------------------------------------------------------------- shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        synchronized (SHAPES) {
            return SHAPES.computeIfAbsent(state, TankBlock::makeShape);
        }
    }

    /** This block's slice of the tank's rough solid boxes. */
    private static VoxelShape makeShape(BlockState state) {
        double ox = state.getValue(X) * 16;
        double oy = state.getValue(Y) * 16;
        double oz = state.getValue(Z) * 16;
        VoxelShape shape = Shapes.empty();
        for (AABB b : state.getValue(KIND).solid) {
            double x1 = Math.max(b.minX, ox), y1 = Math.max(b.minY, oy), z1 = Math.max(b.minZ, oz);
            double x2 = Math.min(b.maxX, ox + 16), y2 = Math.min(b.maxY, oy + 16), z2 = Math.min(b.maxZ, oz + 16);
            if (x2 > x1 && y2 > y1 && z2 > z1) {
                shape = Shapes.or(shape, Block.box(x1 - ox, y1 - oy, z1 - oz, x2 - ox, y2 - oy, z2 - oz));
            }
        }
        return shape;
    }
}
