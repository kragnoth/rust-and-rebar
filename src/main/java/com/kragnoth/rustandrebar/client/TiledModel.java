package com.kragnoth.rustandrebar.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Big seamless textures spread over many blocks, like OptiFine's "repeat" connected textures.
 *
 * <p>Any of our block textures wider than 16 pixels is a sheet of tiles (128 px = 8x8 blocks). Faces drawn
 * with one get their texture coordinates worked out again from where the face sits in the world, so a wall
 * of plating shows one continuous sheet instead of a grid of separate blocks. This also covers stairs,
 * slabs, walls and turned models: whatever the model's own UVs said, the picture lines up with the world.
 */
public class TiledModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<BlockPos> POS = new ModelProperty<>();
    /** Ints per vertex in the block format, and where the position and texture coordinates sit. */
    private static final int STRIDE = 8;
    private static final int UV = 4;

    public TiledModel(BakedModel original) {
        super(original);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        ModelData data = super.getModelData(level, pos, state, modelData);
        return data.derive().with(POS, pos.immutable()).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return getQuads(state, side, rand, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData extraData,
            @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, extraData, renderType);
        BlockPos pos = extraData.get(POS);
        if (pos == null) {
            pos = BlockPos.ZERO; // items, falling and moving blocks: the sheet's first tiles
        }
        List<BakedQuad> out = null;
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad q = quads.get(i);
            int tiles = tilesOf(q.getSprite());
            if (tiles > 1) {
                if (out == null) {
                    out = new ArrayList<>(quads.size());
                    for (int k = 0; k < i; k++) { // not subList: a multipart model's list view doesn't support it
                        out.add(quads.get(k));
                    }
                }
                out.add(retile(q, pos, tiles));
            } else if (out != null) {
                out.add(q);
            }
        }
        return out == null ? quads : out;
    }

    /** How many blocks across a sprite's sheet is: 1 for ordinary 16 px textures and for other mods' sprites. */
    static int tilesOf(TextureAtlasSprite sprite) {
        if (!RustAndRebar.MODID.equals(sprite.contents().name().getNamespace()) || sprite.contents().name().getPath().endsWith("_ct")) {
            return 1; // other mods' sprites, and connected-texture sheets (CasingModel picks their tiles)
        }
        int w = sprite.contents().width();
        return w > 16 && w == sprite.contents().height() ? w / 16 : 1;
    }

    /** The quad with texture coordinates projected from its place in the world onto the sheet. */
    private static BakedQuad retile(BakedQuad q, BlockPos pos, int tiles) {
        int[] v = q.getVertices().clone();
        Direction d = q.getDirection();
        TextureAtlasSprite s = q.getSprite();
        // where the face's middle sits, to know which block's tile it belongs to (vertices on an edge are ambiguous)
        float cu = 0, cv = 0;
        float[] us = new float[4];
        float[] vs = new float[4];
        // only where in the sheet the block is matters, and small numbers keep the arithmetic exact far from spawn
        int bx = Math.floorMod(pos.getX(), tiles);
        int by = Math.floorMod(pos.getY(), tiles);
        int bz = Math.floorMod(pos.getZ(), tiles);
        for (int k = 0; k < 4; k++) {
            float x = bx + Float.intBitsToFloat(v[k * STRIDE]);
            float y = by + Float.intBitsToFloat(v[k * STRIDE + 1]);
            float z = bz + Float.intBitsToFloat(v[k * STRIDE + 2]);
            // across and down the face's plane ("down" is down the world on the sides). Chosen by axis, not by
            // which way the face points, so the inside of a see-through block shows the same pixel as the outside.
            switch (d.getAxis()) {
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
        // getU/getV take 0..1 across the whole sprite (since 1.20.5; it used to be 0..16)
        for (int k = 0; k < 4; k++) {
            float lu = Mth.clamp(us[k] - bu, 0, 1);
            float lv = Mth.clamp(vs[k] - bv, 0, 1);
            v[k * STRIDE + UV] = Float.floatToRawIntBits(s.getU((tu + lu) / tiles));
            v[k * STRIDE + UV + 1] = Float.floatToRawIntBits(s.getV((tv + lv) / tiles));
        }
        return new BakedQuad(v, q.getTintIndex(), d, s, q.isShade(), q.hasAmbientOcclusion());
    }

    /**
     * Items draw from their render passes, and BakedModelWrapper hands back the wrapped model's own passes, which
     * skips this wrapper altogether: a held or inventory block would show its whole 8x8 sheet squeezed onto each
     * face. Put this model back in place of the one it wraps.
     */
    @Override
    public List<BakedModel> getRenderPasses(ItemStack itemStack, boolean fabulous) {
        List<BakedModel> passes = originalModel.getRenderPasses(itemStack, fabulous);
        if (passes.size() == 1 && passes.get(0) == originalModel) {
            return List.of(this);
        }
        return passes;
    }

    /**
     * The item renderer first asks the model for its held/GUI transform, and BakedModelWrapper answers with the
     * wrapped model, so everything after that (the quads) would come from the plain model. Apply the transform,
     * but carry on with this one.
     */
    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack poseStack, boolean leftHand) {
        BakedModel out = originalModel.applyTransform(context, poseStack, leftHand);
        return out == originalModel ? this : out;
    }
}
