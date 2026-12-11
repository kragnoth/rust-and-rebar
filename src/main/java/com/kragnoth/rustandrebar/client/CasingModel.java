package com.kragnoth.rustandrebar.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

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
public class CasingModel extends BakedModelWrapper<BakedModel> {
    public static final TagKey<Block> CASINGS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(RustAndRebar.MODID, "casings"));
    /** The connected-texture sheet; TiledModel leaves sprites named {@code *_ct} alone. */
    public static final ResourceLocation CT_SPRITE = ResourceLocation.fromNamespaceAndPath(RustAndRebar.MODID, "block/rusted_casing_ct");
    private static final ModelProperty<Integer> NEIGHBOURS = new ModelProperty<>();
    private static final int STRIDE = 8;
    private static final int UV = 4;
    private static final int TILES = 4;

    /** The sprite holding this model's frame tiles, and when a neighbouring block counts as more of the same. */
    private final ResourceLocation ctSprite;
    private final BiPredicate<BlockState, BlockState> joins;

    public CasingModel(BakedModel original) {
        this(original, CT_SPRITE, (self, other) -> other.is(CASINGS));
    }

    /** The same connected frame for other blocks (shipping containers): their own frame sheet and joining rule. */
    public CasingModel(BakedModel original, ResourceLocation ctSprite, BiPredicate<BlockState, BlockState> joins) {
        super(original);
        this.ctSprite = ctSprite;
        this.joins = joins;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        ModelData inner = super.getModelData(level, pos, state, modelData);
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
        return inner.derive().with(NEIGHBOURS, mask).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return getQuads(state, side, rand, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        Integer mask = data.get(NEIGHBOURS);
        int neighbours = mask == null ? 0 : mask;
        List<BakedQuad> out = null;
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad q = quads.get(i);
            if (ctSprite.equals(q.getSprite().contents().name())) {
                if (out == null) {
                    out = new ArrayList<>(quads.size());
                    for (int k = 0; k < i; k++) { // not subList: a multipart model's list view doesn't support it
                        out.add(quads.get(k));
                    }
                }
                out.add(connect(q, neighbours));
            } else if (out != null) {
                out.add(q);
            }
        }
        return out == null ? quads : out;
    }

    /** Across and down a face, as world directions (the same axes TiledModel uses, so the sheet lines up the same). */
    private static Direction across(Direction.Axis face) {
        return face == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
    }

    private static Direction down(Direction.Axis face) {
        return face == Direction.Axis.Y ? Direction.SOUTH : Direction.DOWN;
    }

    private static BakedQuad connect(BakedQuad q, int neighbours) {
        Direction d = q.getDirection();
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
        int[] v = q.getVertices().clone();
        TextureAtlasSprite s = q.getSprite();
        for (int k = 0; k < 4; k++) {
            float x = Float.intBitsToFloat(v[k * STRIDE]);
            float y = Float.intBitsToFloat(v[k * STRIDE + 1]);
            float z = Float.intBitsToFloat(v[k * STRIDE + 2]);
            float lu, lv;
            switch (d.getAxis()) {
                case Z -> { lu = x; lv = 1 - y; }
                case X -> { lu = z; lv = 1 - y; }
                default -> { lu = x; lv = z; }
            }
            lu = Mth.clamp(lu, 0, 1);
            lv = Mth.clamp(lv, 0, 1);
            v[k * STRIDE + UV] = Float.floatToRawIntBits(s.getU((tu + lu) / TILES));
            v[k * STRIDE + UV + 1] = Float.floatToRawIntBits(s.getV((tv + lv) / TILES));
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
