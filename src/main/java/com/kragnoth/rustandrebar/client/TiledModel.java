package com.kragnoth.rustandrebar.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;

/**
 * Big seamless textures spread over many blocks, like OptiFine's "repeat" connected textures.
 *
 * <p>Any of our block textures wider than 16 pixels is a sheet of tiles (128 px = 8x8 blocks). Faces drawn
 * with one get their texture coordinates worked out again from where the face sits in the world, so a wall
 * of plating shows one continuous sheet instead of a grid of separate blocks. This also covers stairs,
 * slabs, walls and turned models: whatever the model's own UVs said, the picture lines up with the world.
 */
public class TiledModel extends DelegateBlockStateModel {
    public TiledModel(BlockStateModel original) {
        super(original);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        List<BlockStateModelPart> own = new ArrayList<>();
        super.collectParts(level, pos, state, random, own);
        retile(own, pos, parts);
    }

    /** Drawn without a place in the world: the sheet's first tiles. */
    @Override
    @Deprecated
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        List<BlockStateModelPart> own = new ArrayList<>();
        super.collectParts(random, own);
        retile(own, BlockPos.ZERO, parts);
    }

    private static void retile(List<BlockStateModelPart> from, BlockPos pos, List<BlockStateModelPart> to) {
        for (BlockStateModelPart part : from) {
            to.add(Quads.map(part, q -> retile(q, pos)));
        }
    }

    /** How many blocks across a sprite's sheet is: 1 for ordinary 16 px textures and for other mods' sprites. */
    static int tilesOf(TextureAtlasSprite sprite) {
        if (!RustAndRebar.MODID.equals(sprite.contents().name().getNamespace()) || sprite.contents().name().getPath().endsWith("_ct")) {
            return 1; // other mods' sprites, and connected-texture sheets (CasingModel picks their tiles)
        }
        int w = sprite.contents().width();
        return w > 16 && w == sprite.contents().height() ? w / 16 : 1;
    }

    /** The quad with texture coordinates projected from its place in the world onto the sheet (as it is, if it has no sheet). */
    static BakedQuad retile(BakedQuad q, BlockPos pos) {
        int tiles = tilesOf(q.materialInfo().sprite());
        if (tiles <= 1) {
            return q;
        }
        // where the face's middle sits, to know which block's tile it belongs to (vertices on an edge are ambiguous)
        float cu = 0, cv = 0;
        float[] us = new float[4];
        float[] vs = new float[4];
        // only where in the sheet the block is matters, and small numbers keep the arithmetic exact far from spawn
        int bx = Math.floorMod(pos.getX(), tiles);
        int by = Math.floorMod(pos.getY(), tiles);
        int bz = Math.floorMod(pos.getZ(), tiles);
        for (int k = 0; k < 4; k++) {
            float x = bx + q.position(k).x();
            float y = by + q.position(k).y();
            float z = bz + q.position(k).z();
            // across and down the face's plane ("down" is down the world on the sides). Chosen by axis, not by
            // which way the face points, so the inside of a see-through block shows the same pixel as the outside.
            switch (q.direction().getAxis()) {
                case Z -> { us[k] = x; vs[k] = -y; }
                case X -> { us[k] = z; vs[k] = -y; }
                case Y -> { us[k] = x; vs[k] = z; }
            }
            cu += us[k] / 4;
            cv += vs[k] / 4;
        }
        int bu = Mth.floor(cu);
        int bv = Mth.floor(cv);
        int tu = Math.floorMod(bu, tiles);
        int tv = Math.floorMod(bv, tiles);
        for (int k = 0; k < 4; k++) {
            us[k] = (tu + Mth.clamp(us[k] - bu, 0, 1)) / tiles;
            vs[k] = (tv + Mth.clamp(vs[k] - bv, 0, 1)) / tiles;
        }
        return Quads.withUv(q, us, vs);
    }
}
