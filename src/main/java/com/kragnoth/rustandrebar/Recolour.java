package com.kragnoth.rustandrebar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.TagValueInput;
import org.jetbrains.annotations.Nullable;

/**
 * Repainting dyed blocks that come one block per colour (wool, carpet, concrete, terracotta, glass, beds, banners,
 * candles, shulker boxes, and other mods' blocks named the same way): the block is swapped for its sibling in the
 * brush's colour. Siblings are found by name, {@code <ns>:<colour>_<rest>} or {@code <ns>:<rest>_<colour>}, and only
 * in families that come in all 16 colours, so a red mushroom or a red tulip isn't "painted" into another plant.
 *
 * <p>Everything else carries over: every block state property both blocks share (facing, lit, candle count,
 * waterlogged...), the block entity's data (a shulker box's items, a banner's patterns, a custom name), and both
 * halves of a bed or of a two-block-tall block.
 */
public final class Recolour {
    private Recolour() {}

    /** Dye names, longest first so light_blue/light_gray win over blue/gray. */
    private static final DyeColor[] BY_LENGTH = java.util.Arrays.stream(DyeColor.values())
            .sorted((a, b) -> b.getSerializedName().length() - a.getSerializedName().length())
            .toArray(DyeColor[]::new);

    /** The colour and the rest of a block's name, or null if it isn't named for a dye. */
    private record Family(String namespace, String prefix, String suffix, DyeColor colour) {
        Identifier in(DyeColor c) {
            return Identifier.fromNamespaceAndPath(namespace, prefix + c.getSerializedName() + suffix);
        }
    }

    @Nullable
    private static Family familyOf(Block block) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        String path = id.getPath();
        for (DyeColor c : BY_LENGTH) {
            String n = c.getSerializedName();
            if (path.startsWith(n + "_")) {
                return complete(new Family(id.getNamespace(), "", path.substring(n.length()), c));
            }
            if (path.endsWith("_" + n)) {
                return complete(new Family(id.getNamespace(), path.substring(0, path.length() - n.length()), "", c));
            }
        }
        return null;
    }

    /** Only families with a block in every one of the 16 colours count as dyed blocks. */
    @Nullable
    private static Family complete(Family f) {
        for (DyeColor c : DyeColor.values()) {
            if (!BuiltInRegistries.BLOCK.containsKey(f.in(c))) {
                return null;
            }
        }
        return f;
    }

    /** The block this one becomes in {@code colour}, or null if it isn't a dyed block (or is that colour already). */
    @Nullable
    public static Block sibling(Block block, DyeColor colour) {
        Family f = familyOf(block);
        if (f == null || f.colour() == colour) {
            return null;
        }
        return BuiltInRegistries.BLOCK.getValue(f.in(colour));
    }

    /** {@code to}'s default state with every property it shares with {@code from} copied over. */
    public static BlockState carry(BlockState from, Block to) {
        BlockState out = to.defaultBlockState();
        for (Property<?> p : from.getProperties()) {
            out = copy(from, out, p);
        }
        return out;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> p) {
        return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
    }

    /**
     * Server: repaints the block at {@code pos} (and its other half) in {@code colour}.
     *
     * @return false if it isn't a dyed block or is already that colour
     */
    public static boolean repaint(Level level, BlockPos pos, DyeColor colour) {
        BlockState state = level.getBlockState(pos);
        Block to = sibling(state.getBlock(), colour);
        if (to == null) {
            return false;
        }
        BlockPos other = otherHalf(state, pos);
        BlockState otherState = other == null ? null : level.getBlockState(other);
        if (otherState != null && !otherState.is(state.getBlock())) {
            other = null; // a half on its own: just this block
        }
        // Both halves are set without telling their neighbours first, so neither half sees the other as wrong and
        // breaks itself; then everything around hears about the change.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
        swap(level, pos, state, to, flags);
        if (other != null) {
            swap(level, other, otherState, to, flags);
        }
        level.updateNeighborsAt(pos, to);
        if (other != null) {
            level.updateNeighborsAt(other, to);
        }
        return true;
    }

    private static void swap(Level level, BlockPos pos, BlockState state, Block to, int flags) {
        BlockEntity be = level.getBlockEntity(pos);
        CompoundTag data = be == null ? null : be.saveWithoutMetadata(level.registryAccess());
        if (be instanceof Container c) {
            c.clearContent(); // the contents move to the new block; the old one must not spill them
        }
        level.setBlock(pos, carry(state, to), flags);
        if (data != null) {
            BlockEntity fresh = level.getBlockEntity(pos);
            if (fresh != null) {
                fresh.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
                fresh.setChanged();
                level.sendBlockUpdated(pos, fresh.getBlockState(), fresh.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Where the rest of a two-block block is (the other end of a bed, the other half of something tall), or null. */
    @Nullable
    private static BlockPos otherHalf(BlockState state, BlockPos pos) {
        if (state.hasProperty(BedBlock.PART) && state.hasProperty(BedBlock.FACING)) {
            Direction facing = state.getValue(BedBlock.FACING);
            return state.getValue(BedBlock.PART) == BedPart.FOOT ? pos.relative(facing) : pos.relative(facing.getOpposite());
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        }
        return null;
    }
}
