package com.kragnoth.rustandrebar.gametest;

import static com.kragnoth.rustandrebar.gametest.RustGameTests.check;
import static com.kragnoth.rustandrebar.gametest.RustGameTests.equal;

import com.kragnoth.rustandrebar.DrumBlockEntity;
import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.rustandrebar.compat.slagworks.RustedInlinePumpBlock;
import com.kragnoth.rustandrebar.compat.slagworks.SlagworksCompat;
import com.kragnoth.slagworks.AllBlocks;
import com.kragnoth.slagworks.content.decoration.encasing.EncasingRegistry;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pump.PumpBlock;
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

    private static void dropsOnly(GameTestHelper h, net.minecraft.world.level.block.Block block, ItemStack want) {
        ItemStack pick = new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        var drops = net.minecraft.world.level.block.Block.getDrops(block.defaultBlockState(), h.getLevel(), h.absolutePos(BlockPos.ZERO), null, null, pick);
        check(h, drops.size() == 1 && drops.get(0).is(want.getItem()) && drops.get(0).getCount() == 1, block + " drops " + drops + ", not " + want);
    }
}
