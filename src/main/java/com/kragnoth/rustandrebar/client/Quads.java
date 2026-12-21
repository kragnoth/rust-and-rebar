package com.kragnoth.rustandrebar.client;

import com.mojang.blaze3d.platform.Transparency;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Swapping the texture coordinates of a model's quads, for {@link TiledModel} and {@link CasingModel}. */
final class Quads {
    private Quads() {}

    /**
     * The quad with new texture coordinates, given per vertex as 0..1 across its whole sprite.
     *
     * <p>Minecraft picks a quad's render layer (solid, cutout, translucent) from the pixels its texture coordinates
     * cover, so moving them means picking again: a tile with holes in it must not draw in the solid layer because
     * the one the model asked for had none.
     */
    static BakedQuad withUv(BakedQuad q, float[] us, float[] vs) {
        BakedQuad.MaterialInfo old = q.materialInfo();
        TextureAtlasSprite s = old.sprite();
        float u0 = 1, v0 = 1, u1 = 0, v1 = 0;
        long[] uv = new long[4];
        for (int k = 0; k < 4; k++) {
            uv[k] = UVPair.pack(s.getU(us[k]), s.getV(vs[k]));
            u0 = Math.min(u0, us[k]);
            v0 = Math.min(v0, vs[k]);
            u1 = Math.max(u1, us[k]);
            v1 = Math.max(v1, vs[k]);
        }
        Transparency transparency = s.contents().computeTransparency(u0, v0, u1, v1);
        BakedQuad.MaterialInfo material = BakedQuad.MaterialInfo.of(new Material.Baked(s, false), transparency, old.tintIndex(), old.shade(),
                old.lightEmission(), old.ambientOcclusion());
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), uv[0], uv[1], uv[2], uv[3], q.direction(), material,
                q.bakedNormals(), q.bakedColors());
    }

    /** All the quads put through {@code change}; the same collection back if it changed none of them. */
    static QuadCollection map(QuadCollection quads, UnaryOperator<BakedQuad> change) {
        QuadCollection.Builder out = new QuadCollection.Builder();
        boolean changed = false;
        for (Direction side : SIDES) {
            for (BakedQuad q : quads.getQuads(side)) {
                BakedQuad n = change.apply(q);
                changed |= n != q;
                add(out, side, n);
            }
        }
        return changed ? out.build() : quads;
    }

    /** The same for a part of a block's model. */
    static BlockStateModelPart map(BlockStateModelPart part, UnaryOperator<BakedQuad> change) {
        QuadCollection.Builder out = new QuadCollection.Builder();
        boolean changed = false;
        for (Direction side : SIDES) {
            for (BakedQuad q : part.getQuads(side)) {
                BakedQuad n = change.apply(q);
                changed |= n != q;
                add(out, side, n);
            }
        }
        return changed ? new Part(part, out.build()) : part;
    }

    /** The six culled sides and null, the quads that never cull. */
    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private static void add(QuadCollection.Builder out, @Nullable Direction side, BakedQuad q) {
        if (side == null) {
            out.addUnculledFace(q);
        } else {
            out.addCulledFace(side, q);
        }
    }

    /** A model part with its quads replaced. */
    private record Part(BlockStateModelPart original, QuadCollection quads) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) {
            return quads.getQuads(side);
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return original.useAmbientOcclusion();
        }

        @Override
        public TriState ambientOcclusion() {
            return original.ambientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return original.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return quads.materialFlags();
        }
    }
}
