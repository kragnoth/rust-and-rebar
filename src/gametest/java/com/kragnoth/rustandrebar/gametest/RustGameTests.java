package com.kragnoth.rustandrebar.gametest;

import com.kragnoth.rustandrebar.BracingBlock;
import com.kragnoth.rustandrebar.PurlinBlock;
import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.rustandrebar.TubeLightBlock;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** In-world tests, run headless with {@code ./gradlew runGameTestServer}. Not in the mod's jar. */
@GameTestHolder(RustAndRebar.MODID)
@PrefixGameTestTemplate(false)
public class RustGameTests {
    private static void equal(GameTestHelper h, Object expected, Object actual, String what) {
        h.assertTrue(expected.equals(actual), what + ": expected " + expected + ", got " + actual);
    }

    /** What a structure or schematic does when it is placed turned or mirrored: diagonals and open sides follow. */
    @GameTest(template = "empty")
    public static void turnsWithItsStructure(GameTestHelper h) {
        BlockState brace = RustAndRebar.RUSTED_BRACING.get().defaultBlockState().setValue(BracingBlock.AXIS, Direction.Axis.Z)
                .setValue(BracingBlock.BRACE, BracingBlock.Brace.RISING); // climbs to the east
        equal(h, BracingBlock.Brace.FALLING, brace.rotate(Rotation.CLOCKWISE_180).getValue(BracingBlock.BRACE), "bracing turned half round");
        equal(h, BracingBlock.Brace.FALLING, brace.mirror(Mirror.FRONT_BACK).getValue(BracingBlock.BRACE), "bracing mirrored east to west");
        equal(h, brace, brace.mirror(Mirror.LEFT_RIGHT), "bracing mirrored north to south");
        BlockState purlin = RustAndRebar.RUSTED_PURLIN.get().defaultBlockState().setValue(PurlinBlock.AXIS, Direction.Axis.X); // open to the south
        equal(h, true, purlin.mirror(Mirror.LEFT_RIGHT).getValue(PurlinBlock.FLIPPED), "purlin mirrored north to south");
        equal(h, false, purlin.mirror(Mirror.FRONT_BACK).getValue(PurlinBlock.FLIPPED), "purlin mirrored east to west");
        BlockState light = RustAndRebar.FLUORESCENT_BATTEN.get().defaultBlockState().setValue(TubeLightBlock.FACING, Direction.NORTH);
        equal(h, Direction.SOUTH, light.mirror(Mirror.LEFT_RIGHT).getValue(TubeLightBlock.FACING), "tube light mirrored north to south");
        // a quarter turn four times over, there and back, or two mirrors and a half turn: all of them change nothing
        for (BlockState start : new BlockState[] {brace, brace.setValue(BracingBlock.AXIS, Direction.Axis.X), brace.setValue(BracingBlock.AXIS, Direction.Axis.Y),
                purlin, purlin.setValue(PurlinBlock.AXIS, Direction.Axis.Z), light}) {
            BlockState cw = start.rotate(Rotation.CLOCKWISE_90);
            equal(h, start, cw.rotate(Rotation.COUNTERCLOCKWISE_90), "there and back");
            equal(h, start.rotate(Rotation.CLOCKWISE_180), cw.rotate(Rotation.CLOCKWISE_90), "two quarter turns");
            equal(h, start, start.mirror(Mirror.LEFT_RIGHT).mirror(Mirror.FRONT_BACK).rotate(Rotation.CLOCKWISE_180), "both mirrors and a half turn");
        }
        h.succeed();
    }
}
