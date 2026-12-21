package com.kragnoth.rustandrebar.client;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;

/**
 * {@code rustandrebar:tiled}, the item model our block items use: an ordinary model, but a held or inventory block shows
 * the first tiles of its big sheets ({@link TiledModel}) and the full connected frame ({@link CasingModel}), where the
 * plain model would squeeze the whole 8x8 sheet onto each face.
 */
public record TiledItemModel(Identifier model) implements ItemModel.Unbaked {
    public static final MapCodec<TiledItemModel> CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(Identifier.CODEC.fieldOf("model").forGetter(TiledItemModel::model)).apply(i, TiledItemModel::new));

    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {
        resolver.markDependency(model);
    }

    @Override
    public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
        ModelBaker baker = context.blockModelBaker();
        ResolvedModel resolved = baker.getModel(model);
        TextureSlots textures = resolved.getTopTextureSlots();
        QuadCollection quads = Quads.map(resolved.bakeTopGeometry(textures, baker, BlockModelRotation.IDENTITY),
                q -> TiledModel.retile(CasingModel.connect(q, 0), BlockPos.ZERO));
        return new CuboidItemModelWrapper(List.of(), quads, ModelRenderProperties.fromResolvedModel(baker, resolved, textures), transformation);
    }

    @Override
    public MapCodec<TiledItemModel> type() {
        return CODEC;
    }
}
