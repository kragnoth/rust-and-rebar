package com.kragnoth.rustandrebar.compat.slagworks.client;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.slagworks.content.decoration.bracket.BracketRenderer;
import com.kragnoth.slagworks.content.fluids.FluidTransportBehaviour;
import com.kragnoth.slagworks.content.fluids.FluidTransportBehaviour.AttachmentTypes;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.foundation.blockEntity.SmartBlockEntity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * Our version of Slagworks' pipe attachments. Slagworks works out, per side, whether a pipe ends in a rim (open to
 * nothing, or into a machine) or a drain (into a tank or anything else holding fluid), whether it carries a bracket, and
 * whether it is a three-way-or-more junction, and draws its copper pieces there. We ask it the same questions and draw
 * rusted flanges, drain collars and a junction box of our own. The straight arms themselves are in the blockstates.
 */
final class RustedPipeParts {
    private static final Map<Direction, StandaloneModelKey<BlockStateModelPart>> RIMS = new EnumMap<>(Direction.class);
    private static final Map<Direction, StandaloneModelKey<BlockStateModelPart>> DRAINS = new EnumMap<>(Direction.class);
    private static final StandaloneModelKey<BlockStateModelPart> JUNCTION = key("pipe_junction");

    static {
        for (Direction d : Direction.values()) {
            RIMS.put(d, key("pipe_rim_" + d.getSerializedName()));
            DRAINS.put(d, key("pipe_drain_" + d.getSerializedName()));
        }
    }

    private RustedPipeParts() {}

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

    /** Fills {@code parts} with this pipe's pieces, in place of the ones Slagworks put there. */
    static void extract(SmartBlockEntity be, List<BlockStateModelPart> parts) {
        parts.clear();
        FluidTransportBehaviour transport = be.getBehaviour(FluidTransportBehaviour.TYPE);
        if (transport == null || be.getLevel() == null) {
            return;
        }
        AttachmentTypes[] sides = transport.getCachedRimAttachments();
        for (Direction d : Direction.values()) {
            switch (sides[d.get3DDataValue()]) {
                case RIM, PARTIAL_RIM -> add(parts, RIMS.get(d));
                case DRAIN, PARTIAL_DRAIN -> add(parts, DRAINS.get(d));
                default -> { }
            }
        }
        BracketRenderer.addParts(be, parts);
        if (FluidPipeBlock.shouldDrawCasing(be.getLevel(), be.getBlockPos(), be.getBlockState())) {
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
