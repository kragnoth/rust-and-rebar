package com.kragnoth.rustandrebar.compat.create.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Our version of Create's pipe attachment model. Create works out, per side, whether a pipe ends in a rim (open to
 * nothing, or into a machine) or a drain (into a tank or anything else holding fluid), whether it carries a
 * bracket, and whether it is a three-way-or-more junction; Create then adds its copper pieces. We ask Create the
 * same questions and add rusted flanges, drain collars and a junction box of our own instead. The straight arms
 * themselves are in the blockstates.
 */
public class RustedPipeModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Data> DATA = new ModelProperty<>();

    /** The rim, drain and junction pieces, loaded as standalone models (see {@link #partials()}). */
    private static final Map<Direction, BakedModel> RIMS = new EnumMap<>(Direction.class);
    private static final Map<Direction, BakedModel> DRAINS = new EnumMap<>(Direction.class);
    private static BakedModel junction;

    public RustedPipeModel(BakedModel original) {
        super(original);
    }

    private static ResourceLocation partial(String name) {
        return ResourceLocation.fromNamespaceAndPath(RustAndRebar.MODID, "block/create/" + name);
    }

    /** Every piece to load alongside the block models. */
    public static List<ModelResourceLocation> partials() {
        List<ModelResourceLocation> out = new ArrayList<>();
        for (Direction d : Direction.values()) {
            out.add(ModelResourceLocation.standalone(partial("pipe_rim_" + d.getSerializedName())));
            out.add(ModelResourceLocation.standalone(partial("pipe_drain_" + d.getSerializedName())));
        }
        out.add(ModelResourceLocation.standalone(partial("pipe_junction")));
        return out;
    }

    /** Pick the baked pieces out of the finished models. */
    public static void bind(Function<ModelResourceLocation, BakedModel> models) {
        for (Direction d : Direction.values()) {
            RIMS.put(d, models.apply(ModelResourceLocation.standalone(partial("pipe_rim_" + d.getSerializedName()))));
            DRAINS.put(d, models.apply(ModelResourceLocation.standalone(partial("pipe_drain_" + d.getSerializedName()))));
        }
        junction = models.apply(ModelResourceLocation.standalone(partial("pipe_junction")));
    }

    private record Data(AttachmentTypes[] sides, @Nullable BakedModel bracket, boolean junction) {}

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        ModelData inner = super.getModelData(level, pos, state, modelData);
        AttachmentTypes[] sides = new AttachmentTypes[6];
        FluidTransportBehaviour transport = BlockEntityBehaviour.get(level, pos, FluidTransportBehaviour.TYPE);
        for (Direction d : Direction.values()) {
            sides[d.get3DDataValue()] = transport == null ? AttachmentTypes.NONE : transport.getRenderedRimAttachment(level, pos, state, d);
        }
        BakedModel bracket = null;
        BracketedBlockEntityBehaviour b = BlockEntityBehaviour.get(level, pos, BracketedBlockEntityBehaviour.TYPE);
        if (b != null && b.getBracket() != null) {
            bracket = Minecraft.getInstance().getBlockRenderer().getBlockModel(b.getBracket());
        }
        Data data = new Data(sides, bracket, FluidPipeBlock.shouldDrawCasing(level, pos, state));
        return inner.derive().with(DATA, data).build();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        Data d = data.get(DATA);
        ChunkRenderTypeSet own = super.getRenderTypes(state, rand, data);
        if (d == null) {
            return own;
        }
        List<ChunkRenderTypeSet> sets = new ArrayList<>();
        sets.add(own);
        sets.add(ChunkRenderTypeSet.of(RenderType.cutout()));
        if (d.bracket() != null) {
            sets.add(d.bracket().getRenderTypes(state, rand, data));
        }
        return ChunkRenderTypeSet.union(sets);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        Data d = data.get(DATA);
        if (d == null) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(quads);
        if (d.bracket() != null) {
            out.addAll(d.bracket().getQuads(state, side, rand, data, renderType));
        }
        // our pieces are all cutout
        if (renderType == null || renderType == RenderType.cutout()) {
            for (Direction dir : Direction.values()) {
                BakedModel piece = switch (d.sides()[dir.get3DDataValue()]) {
                    case RIM, PARTIAL_RIM -> RIMS.get(dir);
                    case DRAIN, PARTIAL_DRAIN -> DRAINS.get(dir);
                    default -> null;
                };
                if (piece != null) {
                    out.addAll(piece.getQuads(state, side, rand, ModelData.EMPTY, null));
                }
            }
            if (d.junction() && junction != null) {
                out.addAll(junction.getQuads(state, side, rand, ModelData.EMPTY, null));
            }
        }
        return out;
    }
}
