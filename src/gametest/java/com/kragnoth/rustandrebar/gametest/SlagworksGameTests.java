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
}
