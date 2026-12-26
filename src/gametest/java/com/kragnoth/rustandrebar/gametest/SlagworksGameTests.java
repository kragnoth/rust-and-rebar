package com.kragnoth.rustandrebar.gametest;

import static com.kragnoth.rustandrebar.gametest.RustGameTests.check;
import static com.kragnoth.rustandrebar.gametest.RustGameTests.equal;

import com.kragnoth.rustandrebar.DrumBlockEntity;
import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.rustandrebar.compat.slagworks.RustedInlinePumpBlock;
import com.kragnoth.rustandrebar.compat.slagworks.SlagworksCompat;
import com.kragnoth.slagworks.AllBlocks;
import com.kragnoth.slagworks.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.kragnoth.slagworks.content.decoration.MetalDecorationBlocks;
import com.kragnoth.slagworks.content.decoration.bracket.BracketBlock;
import com.kragnoth.slagworks.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.kragnoth.slagworks.content.decoration.encasing.EncasingRegistry;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pipes.GlassFluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pump.PumpBlock;
import com.kragnoth.slagworks.content.schematics.requirement.ItemRequirement;
import com.kragnoth.slagworks.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.kragnoth.slagworks.foundation.utility.BlockHelper;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The Slagworks blocks, with Slagworks running. */
public final class SlagworksGameTests {
    private SlagworksGameTests() {}

    public static void add() {
        RustGameTests.add("slagworks_inline_pump", SlagworksGameTests::inlinePump);
        RustGameTests.add("slagworks_pipe_forms", SlagworksGameTests::pipeForms);
        RustGameTests.add("slagworks_drops_and_recipes", SlagworksGameTests::dropsAndRecipes);
        RustGameTests.add("slagworks_mixed_run", SlagworksGameTests::mixedRun);
        RustGameTests.add("slagworks_glass_pipe_forms", SlagworksGameTests::glassPipeForms);
        RustGameTests.add("slagworks_bracket", SlagworksGameTests::bracket);
        RustGameTests.add("slagworks_printed", SlagworksGameTests::printed);
        RustGameTests.add("slagworks_saved", SlagworksGameTests::saved);
        RustGameTests.add("slagworks_on_a_bearing", SlagworksGameTests::onABearing);
        RustGameTests.add("slagworks_like_its_own", SlagworksGameTests::likeItsOwn);
    }

    /** Drum, pipe, motor-driven inline pump, pipe, drum: the water moves across. */
    private static void inlinePump(GameTestHelper h) {
        BlockPos pump = new BlockPos(0, 2, 0);
        h.setBlock(pump.west(2), RustAndRebar.RUSTED_DRUM.get());
        h.setBlock(pump.east(2), RustAndRebar.RUSTED_DRUM.get());
        try (Transaction tx = Transaction.openRoot()) {
            h.getBlockEntity(pump.west(2), DrumBlockEntity.class).tank().insert(RustGameTests.water(), 8000, tx);
            tx.commit();
        }
        BlockState pipe = SlagworksCompat.PIPE.get().getAxisState(Direction.Axis.X);
        h.setBlock(pump.west(), pipe);
        h.setBlock(pump.east(), pipe);
        h.setBlock(pump, SlagworksCompat.INLINE_PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST)
                .setValue(RustedInlinePumpBlock.SHAFT, Direction.Axis.Z));
        h.setBlock(pump.north(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
        h.succeedWhen(() -> check(h, h.getBlockEntity(pump.east(2), DrumBlockEntity.class).tank().getFluidAmount() >= 1000, "nothing pumped across"));
    }

    /** Rusted casing encases a rusted pipe, and it stays our pipe with our block entity types. */
    private static void pipeForms(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        h.setBlock(pos, SlagworksCompat.PIPE.get().getAxisState(Direction.Axis.X));
        equal(h, SlagworksCompat.PIPE_BE.get(), h.getBlockEntity(pos, FluidPipeBlockEntity.class).getType(), "pipe's block entity type");
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RustAndRebar.RUSTED_CASING.get()));
        h.useBlock(pos, player);
        h.assertBlockPresent(SlagworksCompat.CASING_ENCASED_PIPE.get(), pos);
        h.assertBlockProperty(pos, FluidPipeBlock.EAST, true);
        equal(h, SlagworksCompat.ENCASED_PIPE_BE.get(), h.getBlockEntity(pos, FluidPipeBlockEntity.class).getType(), "encased pipe's block entity type");
        // wrench the casing off again, then on to the sight glass
        BlockState encased = h.getBlockState(pos);
        SlagworksCompat.CASING_ENCASED_PIPE.get().onWrenched(encased, RustGameTests.click(h, player, pos, Direction.UP));
        h.assertBlockPresent(SlagworksCompat.PIPE.get(), pos);
        SlagworksCompat.PIPE.get().onWrenched(h.getBlockState(pos), RustGameTests.click(h, player, pos, Direction.UP));
        h.assertBlockPresent(SlagworksCompat.GLASS_PIPE.get(), pos);
        SlagworksCompat.GLASS_PIPE.get().onWrenched(h.getBlockState(pos), RustGameTests.click(h, player, pos, Direction.UP));
        h.assertBlockPresent(SlagworksCompat.PIPE.get(), pos);
        check(h, EncasingRegistry.getVariants(AllBlocks.SHAFT.get()).contains(SlagworksCompat.ENCASED_SHAFT.get()), "shaft can't be encased in rusted casing");
        h.succeed();
    }

    /** Encased parts drop the part, the rest drop themselves, and the recipes for this mod loaded. */
    private static void dropsAndRecipes(GameTestHelper h) {
        dropsOnly(h, SlagworksCompat.ENCASED_SHAFT.get(), new ItemStack(AllBlocks.SHAFT.get()));
        dropsOnly(h, SlagworksCompat.ENCASED_COGWHEEL.get(), new ItemStack(AllBlocks.COGWHEEL.get()));
        dropsOnly(h, SlagworksCompat.ENCASED_LARGE_COGWHEEL.get(), new ItemStack(AllBlocks.LARGE_COGWHEEL.get()));
        dropsOnly(h, SlagworksCompat.PIPE.get(), new ItemStack(SlagworksCompat.PIPE.get()));
        dropsOnly(h, SlagworksCompat.PUMP.get(), new ItemStack(SlagworksCompat.PUMP.get()));
        dropsOnly(h, SlagworksCompat.INLINE_PUMP.get(), new ItemStack(SlagworksCompat.INLINE_PUMP.get()));
        for (var item : java.util.List.of(SlagworksCompat.PIPE.get().asItem(), SlagworksCompat.PUMP.get().asItem(), SlagworksCompat.INLINE_PUMP.get().asItem())) {
            var context = net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(h.getLevel());
            boolean made = h.getLevel().getServer().getRecipeManager().getRecipes().stream().flatMap(r -> r.value().display().stream())
                    .anyMatch(d -> d.result().resolveForFirstStack(context).is(item));
            check(h, made, "no recipe makes " + item);
        }
        check(h, SlagworksCompat.PIPE.get().defaultBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), "pipe can't be mined with a pickaxe");
        h.succeed();
    }

    /** Slagworks' pipes into ours and out again: water from a drum goes through every kind of pipe, driven by our mechanical pump. */
    private static void mixedRun(GameTestHelper h) {
        BlockPos from = new BlockPos(0, 2, 0);
        h.setBlock(from, RustAndRebar.RUSTED_DRUM.get());
        try (Transaction tx = Transaction.openRoot()) {
            h.getBlockEntity(from, DrumBlockEntity.class).tank().insert(RustGameTests.water(), 8000, tx);
            tx.commit();
        }
        Direction.Axis x = Direction.Axis.X;
        BlockState encased = SlagworksCompat.CASING_ENCASED_PIPE.get().defaultBlockState().setValue(FluidPipeBlock.EAST, true).setValue(FluidPipeBlock.WEST, true);
        List<BlockState> run = List.of(AllBlocks.FLUID_PIPE.get().getAxisState(x), SlagworksCompat.PIPE.get().getAxisState(x),
                SlagworksCompat.PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST),
                SlagworksCompat.GLASS_PIPE.get().defaultBlockState().setValue(GlassFluidPipeBlock.AXIS, x), AllBlocks.FLUID_PIPE.get().getAxisState(x),
                encased, AllBlocks.GLASS_FLUID_PIPE.get().defaultBlockState().setValue(GlassFluidPipeBlock.AXIS, x), SlagworksCompat.PIPE.get().getAxisState(x));
        BlockPos to = from.east(run.size() + 1);
        h.setBlock(to, RustAndRebar.RUSTED_DRUM.get());
        for (int i = 0; i < run.size(); i++) {
            h.setBlock(from.east(i + 1), run.get(i));
        }
        BlockPos pump = from.east(3);
        h.setBlock(pump.north(), AllBlocks.COGWHEEL.get().defaultBlockState().setValue(BlockStateProperties.AXIS, x));
        h.setBlock(pump.north().west(), AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        h.succeedWhen(() -> check(h, h.getBlockEntity(to, DrumBlockEntity.class).tank().getFluidAmount() >= 1000, "nothing pumped across"));
    }

    /** The sight glass takes our casings, not Slagworks' copper one, and picks, costs and turns back into our pipe. */
    private static void glassPipeForms(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        for (var form : Map.of(RustAndRebar.RUSTED_CASING.get(), SlagworksCompat.CASING_ENCASED_PIPE.get(), RustAndRebar.WEATHERED_CONCRETE.get(),
                SlagworksCompat.ENCASED_PIPE.get()).entrySet()) {
            h.setBlock(pos, SlagworksCompat.GLASS_PIPE.get().defaultBlockState().setValue(GlassFluidPipeBlock.AXIS, Direction.Axis.Z));
            isOurPipe(h, player, pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllBlocks.COPPER_CASING.get()));
            h.useBlock(pos, player);
            h.assertBlockPresent(SlagworksCompat.GLASS_PIPE.get(), pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(form.getKey()));
            h.useBlock(pos, player);
            h.assertBlockPresent(form.getValue(), pos);
            h.assertBlockProperty(pos, FluidPipeBlock.NORTH, true);
            h.assertBlockProperty(pos, FluidPipeBlock.EAST, false);
            isOurPipe(h, player, pos);
            form.getValue().onWrenched(h.getBlockState(pos), RustGameTests.click(h, player, pos, Direction.UP));
            h.assertBlockPresent(SlagworksCompat.PIPE.get(), pos);
        }
        h.succeed();
    }

    /** Picking the block and printing it with the schematicannon both ask for a rusted pipe. */
    private static void isOurPipe(GameTestHelper h, Player player, BlockPos pos) {
        BlockState state = h.getBlockState(pos);
        var pipe = SlagworksCompat.PIPE.get().asItem();
        check(h, state.getCloneItemStack(h.absolutePos(pos), h.getLevel(), false, player).is(pipe), state + " doesn't pick a rusted pipe");
        var needed = ItemRequirement.of(state, h.getLevel().getBlockEntity(h.absolutePos(pos))).getRequiredItems();
        check(h, needed.size() == 1 && needed.get(0).stack.is(pipe), state + " costs " + needed);
    }

    private static BlockState bracketed(GameTestHelper h, BlockPos pos) {
        BlockState bracket = ((BracketBlock) MetalDecorationBlocks.METAL_BRACKET.get()).getSuitableBracket(h.getBlockState(pos), Direction.UP).orElseThrow();
        BlockEntityBehaviour.get(h.getLevel(), h.absolutePos(pos), BracketedBlockEntityBehaviour.TYPE).applyBracket(bracket);
        return bracket;
    }

    private static BlockState bracketAt(GameTestHelper h, BlockPos pos) {
        var behaviour = BlockEntityBehaviour.get(h.getLevel(), h.absolutePos(pos), BracketedBlockEntityBehaviour.TYPE);
        return behaviour == null ? null : behaviour.getBracket();
    }

    /** A bracket keeps the pipe from connecting sideways; wrenching it off connects it again. */
    private static void bracket(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        h.setBlock(pos, SlagworksCompat.PIPE.get().getAxisState(Direction.Axis.X));
        bracketed(h, pos);
        h.setBlock(pos.south(), AllBlocks.FLUID_PIPE.get().getAxisState(Direction.Axis.Z));
        h.assertBlockProperty(pos, FluidPipeBlock.SOUTH, false);
        SlagworksCompat.PIPE.get().onWrenched(h.getBlockState(pos), RustGameTests.click(h, h.makeMockPlayer(GameType.SURVIVAL), pos, Direction.UP));
        h.assertBlockPresent(SlagworksCompat.PIPE.get(), pos);
        check(h, bracketAt(h, pos) == null, "the bracket is still there");
        h.assertBlockProperty(pos, FluidPipeBlock.SOUTH, true);
        h.succeed();
    }

    private static List<BlockState> everyKind() {
        Direction.Axis x = Direction.Axis.X;
        return List.of(SlagworksCompat.PIPE.get().getAxisState(x), SlagworksCompat.GLASS_PIPE.get().defaultBlockState().setValue(GlassFluidPipeBlock.AXIS, x),
                SlagworksCompat.CASING_ENCASED_PIPE.get().defaultBlockState().setValue(FluidPipeBlock.EAST, true).setValue(FluidPipeBlock.WEST, true),
                SlagworksCompat.ENCASED_PIPE.get().defaultBlockState().setValue(FluidPipeBlock.EAST, true).setValue(FluidPipeBlock.WEST, true),
                SlagworksCompat.PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST),
                SlagworksCompat.INLINE_PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST).setValue(RustedInlinePumpBlock.SHAFT, Direction.Axis.Z));
    }

    /** A schematic puts every block down with its own block entity, and the pipe's bracket with it. */
    private static void printed(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        BlockPos copy = pos.south(3);
        for (BlockState state : everyKind()) {
            h.setBlock(pos, state);
            var be = h.getLevel().getBlockEntity(h.absolutePos(pos));
            BlockState bracket = state.is(SlagworksCompat.PIPE.get()) ? bracketed(h, pos) : null;
            var data = BlockHelper.prepareBlockEntityData(h.getLevel(), state, be);
            BlockHelper.placeSchematicBlock(h.getLevel(), state, h.absolutePos(copy), ItemStack.EMPTY, data);
            equal(h, state, h.getBlockState(copy), "printed block");
            equal(h, be.getType(), h.getLevel().getBlockEntity(h.absolutePos(copy)).getType(), "printed block entity");
            check(h, bracket == bracketAt(h, copy), "printed " + state + " with bracket " + bracketAt(h, copy));
            h.setBlock(copy, net.minecraft.world.level.block.Blocks.AIR);
        }
        h.succeed();
    }

    /** Every block entity comes back from its saved data as it was, under the ids old worlds have. */
    private static void saved(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        List<String> ids = List.of("rusted_fluid_pipe", "rusted_glass_fluid_pipe", "rusted_encased_fluid_pipe", "rusted_encased_fluid_pipe",
                "rusted_mechanical_pump", "rusted_inline_pump");
        for (int i = 0; i < ids.size(); i++) {
            BlockState state = everyKind().get(i);
            h.setBlock(pos, state);
            if (i == 0) {
                bracketed(h, pos);
            }
            var registries = h.getLevel().registryAccess();
            var data = h.getLevel().getBlockEntity(h.absolutePos(pos)).saveWithFullMetadata(registries);
            equal(h, RustAndRebar.MODID + ":" + ids.get(i), data.getStringOr("id", ""), "saved id");
            var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(h.absolutePos(pos), state, data, registries);
            check(h, loaded != null, state + " doesn't load");
            equal(h, data, loaded.saveWithFullMetadata(registries), "saved data");
            check(h, i != 0 || data.contains("Bracket"), "the bracket isn't saved");
        }
        h.succeed();
    }

    /** A bearing picks a bracketed pipe up and puts it back with its bracket. */
    private static void onABearing(GameTestHelper h) {
        BlockPos bearing = new BlockPos(0, 2, 0);
        BlockPos pos = bearing.above();
        h.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        h.setBlock(pos, SlagworksCompat.PIPE.get().getAxisState(Direction.Axis.X));
        BlockState bracket = bracketed(h, pos);
        BlockState pipe = h.getBlockState(pos);
        h.runAfterDelay(5, () -> {
            // both in one tick: a bearing that isn't turned puts its load down again by itself
            var be = h.getBlockEntity(bearing, MechanicalBearingBlockEntity.class);
            be.assemble();
            h.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, pos);
            be.disassemble();
            equal(h, pipe, h.getBlockState(pos), "pipe put back");
            check(h, bracket == bracketAt(h, pos), "the bracket is now " + bracketAt(h, pos));
            h.succeed();
        });
    }

    /** What a block is to the world around it, beyond how it looks and how hard it is: the same as Slagworks' own. */
    private static void likeItsOwn(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        var ours = everyKind();
        var theirs = List.of(AllBlocks.FLUID_PIPE.get(), AllBlocks.GLASS_FLUID_PIPE.get(), AllBlocks.ENCASED_FLUID_PIPE.get(), AllBlocks.ENCASED_FLUID_PIPE.get(),
                AllBlocks.MECHANICAL_PUMP.get());
        for (int i = 0; i < theirs.size(); i++) {
            BlockState state = theirs.get(i).withPropertiesOf(ours.get(i));
            h.setBlock(pos, ours.get(i));
            BlockPos at = h.absolutePos(pos);
            equal(h, state.isSolid(), ours.get(i).isSolid(), ours.get(i) + " solid");
            equal(h, state.isRedstoneConductor(h.getLevel(), at), ours.get(i).isRedstoneConductor(h.getLevel(), at), ours.get(i) + " redstone conductor");
            equal(h, state.canOcclude(), ours.get(i).canOcclude(), ours.get(i) + " occludes");
            equal(h, state.getPistonPushReaction(), ours.get(i).getPistonPushReaction(), ours.get(i) + " push reaction");
        }
        h.succeed();
    }

    private static void dropsOnly(GameTestHelper h, net.minecraft.world.level.block.Block block, ItemStack want) {
        ItemStack pick = new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        var drops = net.minecraft.world.level.block.Block.getDrops(block.defaultBlockState(), h.getLevel(), h.absolutePos(BlockPos.ZERO), null, null, pick);
        check(h, drops.size() == 1 && drops.get(0).is(want.getItem()) && drops.get(0).getCount() == 1, block + " drops " + drops + ", not " + want);
    }
}
