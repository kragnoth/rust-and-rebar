package com.kragnoth.rustandrebar.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

/**
 * Connected textures for the rusted casing, done the way Create does its casings (a connected-texture sheet whose
 * tiles a model wrapper picks per face from the neighbours; see Create's CTModel and ConnectedTextureBehaviour,
 * MIT licensed). Ours is a small standalone version so the casing works without Create.
 *
 * <p>Each outer face of a casing model carries a second, cutout layer drawn with {@code rusted_casing_ct}: a 4x4
 * sheet holding the angle-iron frame for every combination of the four edges (bit 1 top, 2 right, 4 bottom, 8 left).
 * For each such quad we look at the four blocks around the face in its own plane; an edge whose neighbour is also
 * casing (anything in {@code rustandrebar:casings}) drops its frame. The frame lies flush on the face, like Create's,
 * and the riveted plating sheet beneath still flows across every block. Items show the full frame.
 */
public class CasingModel extends DelegateBlockStateModel {
    public static final TagKey<Block> CASINGS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(RustAndRebar.MODID, "casings"));
    private static final int TILES = 4;

    /** When a neighbouring block counts as more of the same. */
    private final BiPredicate<BlockState, BlockState> joins;

    public CasingModel(BlockStateModel original) {
        this(original, (self, other) -> other.is(CASINGS));
    }

    /** The same connected frame for other blocks (shipping containers): their own joining rule. */
    public CasingModel(BlockStateModel original, BiPredicate<BlockState, BlockState> joins) {
        super(original);
        this.joins = joins;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        int mask = 0;
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            // What the neighbour shows towards us, not what it is: a Create copycat holding a casing (or a container
            // wall) answers with its material, so frames drop between the two. Ordinary blocks answer with themselves.
            BlockState shown = level.getBlockState(np).getAppearance(level, np, d.getOpposite(), state, pos);
            if (joins.test(state, shown)) {
                mask |= 1 << d.get3DDataValue();
            }
        }
        List<BlockStateModelPart> own = new ArrayList<>();
        super.collectParts(level, pos, state, random, own);
        connect(own, mask, parts);
    }

    /** Drawn without a place in the world: the full frame. */
    @Override
    @Deprecated
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        List<BlockStateModelPart> own = new ArrayList<>();
        super.collectParts(random, own);
        connect(own, 0, parts);
    }

    private static void connect(List<BlockStateModelPart> from, int neighbours, List<BlockStateModelPart> to) {
        for (BlockStateModelPart part : from) {
            to.add(Quads.map(part, q -> connect(q, neighbours)));
        }
    }

    /** Across and down a face, as world directions (the same axes TiledModel uses, so the sheet lines up the same). */
    private static Direction across(Direction.Axis face) {
        return face == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
    }

    private static Direction down(Direction.Axis face) {
        return face == Direction.Axis.Y ? Direction.SOUTH : Direction.DOWN;
    }

    /** A frame quad (its sprite is one of our {@code *_ct} sheets) with the tile for these neighbours; any other as it is. */
    static BakedQuad connect(BakedQuad q, int neighbours) {
        Identifier sprite = q.materialInfo().sprite().contents().name();
        if (!RustAndRebar.MODID.equals(sprite.getNamespace()) || !sprite.getPath().endsWith("_ct")) {
            return q;
        }
        Direction d = q.direction();
        Direction right = across(d.getAxis());
        Direction bottom = down(d.getAxis());
        int frame = 0;
        if ((neighbours & (1 << bottom.getOpposite().get3DDataValue())) == 0) {
            frame |= 1;
        }
        if ((neighbours & (1 << right.get3DDataValue())) == 0) {
            frame |= 2;
        }
        if ((neighbours & (1 << bottom.get3DDataValue())) == 0) {
            frame |= 4;
        }
        if ((neighbours & (1 << right.getOpposite().get3DDataValue())) == 0) {
            frame |= 8;
        }
        int tu = frame % TILES;
        int tv = frame / TILES;
        float[] us = new float[4];
        float[] vs = new float[4];
        for (int k = 0; k < 4; k++) {
            float x = q.position(k).x();
            float y = q.position(k).y();
            float z = q.position(k).z();
            float lu, lv;
            switch (d.getAxis()) {
                case Z -> { lu = x; lv = 1 - y; }
                case X -> { lu = z; lv = 1 - y; }
                default -> { lu = x; lv = z; }
            }
            us[k] = (tu + Mth.clamp(lu, 0, 1)) / TILES;
            vs[k] = (tv + Mth.clamp(lv, 0, 1)) / TILES;
        }
        return Quads.withUv(q, us, vs);
    }
}
