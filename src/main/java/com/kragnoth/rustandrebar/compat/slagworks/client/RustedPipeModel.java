package com.kragnoth.rustandrebar.compat.slagworks.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.rustandrebar.compat.slagworks.SlagworksCompat;
import com.kragnoth.slagworks.content.fluids.PipeAttachmentModel;
import com.kragnoth.slagworks.content.fluids.PipeModelData;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * The block model of the rusted pipes and pumps, with our version of Slagworks' pipe attachments. Slagworks works out, per
 * side, whether a pipe ends in a rim (open to nothing, or into a machine) or a drain (into a tank or anything else holding
 * fluid), whether it carries a bracket, and whether it is a three-way-or-more junction, and hands that to the block's model
 * as model data. Slagworks' own model adds copper pieces there; this one adds rusted flanges, drain collars and a junction
 * box, so they are part of the chunk like the rest of the pipe. The straight arms themselves are in the blockstates.
 */
final class RustedPipeModel extends PipeAttachmentModel {
    private static final Map<Direction, StandaloneModelKey<BlockStateModelPart>> RIMS = new EnumMap<>(Direction.class);
    private static final Map<Direction, StandaloneModelKey<BlockStateModelPart>> DRAINS = new EnumMap<>(Direction.class);
    private static final StandaloneModelKey<BlockStateModelPart> JUNCTION = key("pipe_junction");

    static {
        for (Direction d : Direction.values()) {
            RIMS.put(d, key("pipe_rim_" + d.getSerializedName()));
            DRAINS.put(d, key("pipe_drain_" + d.getSerializedName()));
        }
    }

    private RustedPipeModel(BlockStateModel original) {
        super(original, true);
    }

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> model(name).toString());
    }

    private static Identifier model(String name) {
        return Identifier.fromNamespaceAndPath(RustAndRebar.MODID, "block/create/" + name);
    }

    static void register(ModelEvent.RegisterStandalone event) {
        for (Direction d : Direction.values()) {
            event.register(RIMS.get(d), SimpleUnbakedStandaloneModel.simpleModelWrapper(model("pipe_rim_" + d.getSerializedName())));
            event.register(DRAINS.get(d), SimpleUnbakedStandaloneModel.simpleModelWrapper(model("pipe_drain_" + d.getSerializedName())));
        }
        event.register(JUNCTION, SimpleUnbakedStandaloneModel.simpleModelWrapper(model("pipe_junction")));
    }

    /** Outside our other model wrappers (they run at normal priority), which are for the block's own model only. */
    static void wrap(ModelEvent.ModifyBakingResult event) {
        Set<Block> blocks = Set.of(SlagworksCompat.PIPE.get(), SlagworksCompat.GLASS_PIPE.get(), SlagworksCompat.ENCASED_PIPE.get(),
                SlagworksCompat.CASING_ENCASED_PIPE.get(), SlagworksCompat.PUMP.get(), SlagworksCompat.INLINE_PUMP.get());
        event.getBakingResult().blockStateModels()
                .replaceAll((state, model) -> blocks.contains(state.getBlock()) ? new RustedPipeModel(model) : model);
    }

    /** This pipe's pieces, in place of the copper ones. */
    @Override
    protected void addParts(PipeModelData data, RandomSource random, List<BlockStateModelPart> parts) {
        for (Direction d : Direction.values()) {
            switch (data.attachments().get(d.get3DDataValue())) {
                case RIM, PARTIAL_RIM -> add(parts, RIMS.get(d));
                case DRAIN, PARTIAL_DRAIN -> add(parts, DRAINS.get(d));
                default -> { }
            }
        }
        addBracket(data, random, parts);
        if (data.encased()) {
            add(parts, JUNCTION);
        }
    }

    private static void add(List<BlockStateModelPart> parts, StandaloneModelKey<BlockStateModelPart> key) {
        BlockStateModelPart part = Minecraft.getInstance().getModelManager().getStandaloneModel(key);
        if (part != null) {
            parts.add(part);
        }
    }
}
