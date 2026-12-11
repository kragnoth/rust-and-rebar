package com.kragnoth.rustandrebar;

import java.util.List;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;

/**
 * The tanks the Boilermaker's Wrench raises. Sizes are in blocks; the rough solid boxes (in pixels across the
 * whole structure) give the hitbox, the detailed look comes from the models (dev/make_data.py). Each tank is built
 * from drums (8 buckets each) and some framing: girders for the water tower, lattice masts for the large one.
 */
public enum TankKind implements StringRepresentable {
    /** 2x2x2 drums on the ground: 64 buckets. */
    GROUND("ground", 2, 2, 8, 0, -1, -1, List.of(new AABB(1, 0, 1, 31, 32, 31))),
    /** A 3x3x3 tank on a railed deck and four girder legs: 4 high, 216 buckets. */
    TOWER("tower", 3, 4, 27, 4, 1, 0, List.of(
            new AABB(3, 0, 3, 9, 16, 9), new AABB(39, 0, 3, 45, 16, 9), new AABB(3, 0, 39, 9, 16, 45), new AABB(39, 0, 39, 45, 16, 45),
            // deck and frame, with a hatch where the ladder comes up (x 17-31 on the north edge)
            new AABB(0, 13, 6, 48, 17, 48), new AABB(0, 13, 0, 17, 17, 6), new AABB(31, 13, 0, 48, 17, 6),
            new AABB(0, 17, 0, 17, 25, 1), new AABB(31, 17, 0, 48, 25, 1), new AABB(0, 17, 47, 48, 25, 48),
            new AABB(0, 17, 1, 1, 25, 47), new AABB(47, 17, 1, 48, 25, 47),
            // the tank, stepped back behind the ladder so a player can stand in it and climb
            new AABB(3, 17, 6, 45, 64, 45), new AABB(3, 17, 3, 17, 64, 6), new AABB(31, 17, 3, 45, 64, 6))),
    /**
     * The large water tower: a 3x3x6 tank (54 drums, 432 buckets, Create's 54-block tank) on a 5x5 deck with a
     * walkway all round, carried by four lattice legs three blocks tall; 9 high. One ladder column runs from the
     * ground, up through a notch in the deck's edge, then on up the tank's side to the roof.
     */
    LARGE_TOWER("large_tower", 5, 9, 54, 12, 2, 0, List.of(
            new AABB(4, 0, 4, 12, 47, 12), new AABB(68, 0, 4, 76, 47, 12), new AABB(4, 0, 68, 12, 47, 76), new AABB(68, 0, 68, 76, 47, 76),
            // deck, with a notch in its north edge where the ladder comes up (x 32-48, z 0-10)
            new AABB(0, 44, 10, 80, 49, 80), new AABB(0, 44, 0, 32, 49, 10), new AABB(48, 44, 0, 80, 49, 10),
            // railing, with a gap at the notch
            new AABB(0, 49, 0, 32, 57, 1), new AABB(48, 49, 0, 80, 57, 1), new AABB(0, 49, 79, 80, 57, 80),
            new AABB(0, 49, 1, 1, 57, 79), new AABB(79, 49, 1, 80, 57, 79),
            // the tank and its roof
            new AABB(16, 49, 16, 64, 139, 64), new AABB(24, 139, 24, 56, 143, 56)));

    private final String name;
    public final int width;
    public final int height;
    public final int drums;
    /** How many framing items it takes (and gives back): see {@link #frameItem()}. */
    public final int frames;
    /** The column of blocks (x, z within the tank) that is a ladder, or -1. */
    public final int ladderX;
    public final int ladderZ;
    public final List<AABB> solid;

    TankKind(String name, int width, int height, int drums, int frames, int ladderX, int ladderZ, List<AABB> solid) {
        this.name = name;
        this.width = width;
        this.height = height;
        this.drums = drums;
        this.frames = frames;
        this.ladderX = ladderX;
        this.ladderZ = ladderZ;
        this.solid = solid;
    }

    /** What the framing is made of (and what the wrench's offhand must hold to pick this tank). */
    public Item frameItem() {
        return switch (this) {
            case GROUND -> RustAndRebar.RUSTED_DRUM_ITEM.get();
            case TOWER -> RustAndRebar.RUSTED_GIRDER.get().asItem();
            case LARGE_TOWER -> RustAndRebar.LATTICE_MAST.get().asItem();
        };
    }

    /** 8 buckets for every drum that went into it. */
    public int capacity() {
        return drums * DrumBlockEntity.CAPACITY;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
