package com.kragnoth.rustandrebar.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.kragnoth.rustandrebar.BracingBlock;
import com.kragnoth.rustandrebar.DrumBlockEntity;
import com.kragnoth.rustandrebar.DrumItem;
import com.kragnoth.rustandrebar.Paint;
import com.kragnoth.rustandrebar.PurlinBlock;
import com.kragnoth.rustandrebar.Recolour;
import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.rustandrebar.TankBlockEntity;
import com.kragnoth.rustandrebar.TankKind;
import com.kragnoth.rustandrebar.TubeLightBlock;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** In-world tests, run headless with {@code ./gradlew runGameTestServer}. Not in the mod's jar. */
@Mod(RustAndRebar.MODID)
public class RustGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, RustAndRebar.MODID);
    private static final List<String> NAMES = new ArrayList<>();

    // not constants: fluids have no components yet while mods are being constructed
    static FluidResource water() {
        return FluidResource.of(Fluids.WATER);
    }

    static FluidResource lava() {
        return FluidResource.of(Fluids.LAVA);
    }

    public RustGameTests(IEventBus modBus) {
        add("data_loads", RustGameTests::dataLoads);
        add("ground_tank", RustGameTests::groundTank);
        add("tank_dismantled", RustGameTests::tankDismantled);
        add("drum_keeps_fluid", RustGameTests::drumKeepsFluid);
        add("drum_item_handler", RustGameTests::drumItemHandler);
        add("drum_bucket_mode", RustGameTests::drumBucketMode);
        add("recolour_keeps_contents", RustGameTests::recolourKeepsContents);
        add("paintbrush", RustGameTests::paintbrush);
        add("turns_with_its_structure", RustGameTests::turnsWithItsStructure);
        for (String industry : new String[] {"Create", "Slagworks"}) {
            if (!ModList.get().isLoaded(industry.toLowerCase(java.util.Locale.ROOT))) continue;
            try {
                Class.forName("com.kragnoth.rustandrebar.gametest." + industry + "GameTests").getMethod("add").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        FUNCTIONS.register(modBus);
        modBus.addListener(RustGameTests::register);
    }

    static void add(String name, Consumer<GameTestHelper> test) {
        FUNCTIONS.register(name, () -> test);
        NAMES.add(name);
    }

    private static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(id("default"));
        for (String name : NAMES) {
            event.registerTest(id(name), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                    new TestData<>(env, Identifier.withDefaultNamespace("empty"), 400, 0, true, net.minecraft.world.level.block.Rotation.NONE, false, 1, 1, false, 12)));
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(RustAndRebar.MODID, path);
    }

    static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) {
            h.fail(what);
        }
    }

    static void equal(GameTestHelper h, Object expected, Object got, String what) {
        check(h, expected.equals(got), what + ": expected " + expected + ", got " + got);
    }

    /** Every recipe and loot table of ours whose conditions hold parsed, and every block has a loot table. */
    private static void dataLoads(GameTestHelper h) {
        var server = h.getLevel().getServer();
        List<String> missing = new ArrayList<>();
        int recipes = 0;
        for (var e : server.getResourceManager().listResources("recipe", i -> i.getNamespace().equals(RustAndRebar.MODID)).entrySet()) {
            try (Reader r = e.getValue().openAsReader()) {
                if (!conditionsHold(JsonParser.parseReader(r))) {
                    continue;
                }
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
            String path = e.getKey().getPath();
            recipes++;
            if (server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id(path.substring("recipe/".length(), path.length() - ".json".length())))).isEmpty()) {
                missing.add(path);
            }
        }
        var loot = server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE);
        for (Block b : BuiltInRegistries.BLOCK) {
            Identifier key = BuiltInRegistries.BLOCK.getKey(b);
            if (key.getNamespace().equals(RustAndRebar.MODID) && b != RustAndRebar.TANK.get() && b.getLootTable().map(t -> loot.get(t).isEmpty()).orElse(true)) {
                missing.add("loot table of " + key);
            }
        }
        check(h, recipes > 150, "only " + recipes + " recipes found");
        check(h, missing.isEmpty(), "not loaded: " + missing);
        h.succeed();
    }

    private static boolean conditionsHold(JsonElement json) {
        JsonArray conditions = json.getAsJsonObject().getAsJsonArray("neoforge:conditions");
        if (conditions != null) {
            for (JsonElement c : conditions) {
                if (!conditionHolds(c.getAsJsonObject())) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The two kinds our data uses: a mod being there, and any of several being true. */
    private static boolean conditionHolds(com.google.gson.JsonObject condition) {
        if (condition.get("type").getAsString().equals("neoforge:or")) {
            for (JsonElement c : condition.getAsJsonArray("values")) {
                if (conditionHolds(c.getAsJsonObject())) {
                    return true;
                }
            }
            return false;
        }
        return ModList.get().isLoaded(condition.get("modid").getAsString());
    }

    static ItemStack drum(int water) {
        ItemStack stack = new ItemStack(RustAndRebar.RUSTED_DRUM_ITEM.get());
        if (water > 0) {
            stack.set(RustAndRebar.FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, water)));
        }
        return stack;
    }

    static UseOnContext click(GameTestHelper h, Player player, BlockPos pos, Direction face) {
        BlockPos at = h.absolutePos(pos);
        return new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), face, at, false));
    }

    private static final BlockPos FLOOR = new BlockPos(0, 1, 0);

    /** Raises a ground tank from 7 empty drums and one holding 3 buckets; its corner. */
    private static BlockPos raise(GameTestHelper h, Player player) {
        h.setBlock(FLOOR, Blocks.STONE);
        Vec3 away = Vec3.atCenterOf(h.absolutePos(new BlockPos(-4, 2, -4)));
        player.setPos(away.x, away.y, away.z);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RustAndRebar.BOILERMAKER_WRENCH.get()));
        player.setItemInHand(InteractionHand.OFF_HAND, drum(0).copyWithCount(7));
        player.getInventory().setItem(5, drum(3000));
        var result = player.getMainHandItem().useOn(click(h, player, FLOOR, Direction.UP));
        check(h, result.consumesAction(), "the wrench raised no tank: " + result);
        for (BlockPos p : BlockPos.betweenClosed(-1, 2, -1, 1, 3, 1)) {
            if (h.getBlockState(p).is(RustAndRebar.TANK.get())) {
                return p.immutable(); // lowest x, y, z comes first
            }
        }
        h.fail("no tank blocks");
        return FLOOR;
    }

    private static int tankBlocks(GameTestHelper h) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(-3, 1, -3, 3, 6, 3)) {
            n += h.getBlockState(p).is(RustAndRebar.TANK.get()) ? 1 : 0;
        }
        return n;
    }

    private static void groundTank(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos corner = raise(h, player);
        equal(h, 8, tankBlocks(h), "tank blocks");
        check(h, player.getOffhandItem().isEmpty() && player.getInventory().getItem(5).isEmpty(), "drums weren't used up");
        TankBlockEntity be = h.getBlockEntity(corner, TankBlockEntity.class);
        equal(h, 3000, be.tank().getFluidAmount(), "fluid poured in from the drums");
        equal(h, TankKind.GROUND.capacity(), be.tank().getCapacity(), "capacity");
        // through another of its blocks, as a pipe would
        var side = h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(corner.offset(1, 1, 1)), Direction.UP);
        check(h, side != null, "no fluid handler on the far corner");
        try (Transaction tx = Transaction.openRoot()) {
            equal(h, 0, side.insert(lava(), 1000, tx), "lava into water");
            equal(h, 1000, side.insert(water(), 1000, tx), "water in");
            tx.commit();
        }
        try (Transaction tx = Transaction.openRoot()) {
            side.extract(water(), 2000, tx); // and roll back
        }
        equal(h, 4000, be.tank().getFluidAmount(), "fluid after pumping");
        // an ordinary break is refused; a command that takes one block out takes the lot
        ServerLevel level = h.getLevel();
        BlockPos one = h.absolutePos(corner.offset(1, 0, 0));
        player.setShiftKeyDown(false);
        check(h, !level.getBlockState(one).onDestroyedByPlayer(level, one, player, ItemStack.EMPTY, true, Fluids.EMPTY.defaultFluidState()), "broke without sneaking");
        equal(h, 8, tankBlocks(h), "tank blocks after a refused break");
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level),
                "setblock " + one.getX() + " " + one.getY() + " " + one.getZ() + " minecraft:air");
        equal(h, 0, tankBlocks(h), "tank blocks after /setblock air");
        h.succeed();
    }

    private static void tankDismantled(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos corner = raise(h, player);
        ServerLevel level = h.getLevel();
        BlockPos one = h.absolutePos(corner.offset(0, 1, 1));
        level.getBlockState(one).onDestroyedByPlayer(level, one, player, ItemStack.EMPTY, true, Fluids.EMPTY.defaultFluidState());
        equal(h, 0, tankBlocks(h), "tank blocks left");
        h.runAfterDelay(2, () -> {
            int drums = h.getEntities(EntityType.ITEM, corner, 6).stream().map(ItemEntity::getItem)
                    .filter(s -> s.is(RustAndRebar.RUSTED_DRUM_ITEM.get())).mapToInt(ItemStack::getCount).sum();
            equal(h, 8, drums, "drums dropped");
            h.succeed();
        });
    }

    private static void drumKeepsFluid(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        h.setBlock(pos, RustAndRebar.RUSTED_DRUM.get());
        DrumBlockEntity be = h.getBlockEntity(pos, DrumBlockEntity.class);
        try (Transaction tx = Transaction.openRoot()) {
            equal(h, 2500, be.tank().insert(water(), 2500, tx), "water in");
            tx.commit();
        }
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(pos);
        BlockState state = level.getBlockState(at);
        check(h, state.getAnalogOutputSignal(level, at, Direction.NORTH) == 5, "comparator signal " + state.getAnalogOutputSignal(level, at, Direction.NORTH));
        // saved and loaded
        BlockEntity loaded = BlockEntity.loadStatic(at, state, be.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        equal(h, 2500, ((DrumBlockEntity) loaded).tank().getFluidAmount(), "fluid after saving and loading");
        // broken and placed again
        List<ItemStack> drops = Block.getDrops(state, level, at, be);
        equal(h, 1, drops.size(), "drops");
        equal(h, 2500, DrumItem.contents(drops.get(0)).getAmount(), "fluid in the dropped drum");
        BlockPos next = pos.above(2);
        h.setBlock(next, RustAndRebar.RUSTED_DRUM.get());
        DrumBlockEntity placed = h.getBlockEntity(next, DrumBlockEntity.class);
        placed.applyComponentsFromItemStack(drops.get(0));
        equal(h, 2500, placed.tank().getFluidAmount(), "fluid in the drum placed from it");
        h.succeed();
    }

    private static void drumItemHandler(GameTestHelper h) {
        ItemStack stack = drum(0);
        var handler = ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM);
        check(h, handler != null, "no fluid handler on the drum item");
        try (Transaction tx = Transaction.openRoot()) {
            equal(h, 8000, handler.insert(water(), 9000, tx), "filled");
            tx.commit();
        }
        equal(h, 8000, DrumItem.contents(stack).getAmount(), "contents");
        try (Transaction tx = Transaction.openRoot()) {
            equal(h, 8000, handler.extract(water(), 8000, tx), "drained");
            tx.commit();
        }
        check(h, ItemStack.isSameItemSameComponents(stack, drum(0)), "an emptied drum doesn't stack with a new one");
        var several = ItemAccess.forStack(drum(0).copyWithCount(3)).getCapability(Capabilities.Fluid.ITEM);
        try (Transaction tx = Transaction.openRoot()) {
            equal(h, 0, several.insert(water(), 3000, tx), "filled a whole stack");
        }
        h.succeed();
    }

    private static void drumBucketMode(GameTestHelper h) {
        BlockPos water = new BlockPos(0, 1, 0);
        for (Direction d : Direction.values()) {
            h.setBlock(water.relative(d), d == Direction.UP ? Blocks.AIR : Blocks.STONE);
        }
        h.setBlock(water, Blocks.WATER);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        Vec3 above = Vec3.atBottomCenterOf(h.absolutePos(water.above()));
        player.setPos(above.x, above.y, above.z);
        player.setXRot(90);
        ItemStack stack = drum(0);
        stack.set(RustAndRebar.BUCKET_MODE.get(), true);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        equal(h, 1000, DrumItem.contents(player.getMainHandItem()).getAmount(), "scooped up");
        h.assertBlockPresent(Blocks.AIR, water);
        player.getMainHandItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        equal(h, 0, DrumItem.contents(player.getMainHandItem()).getAmount(), "left after pouring");
        h.assertBlockPresent(Blocks.WATER, water);
        h.succeed();
    }

    private static void recolourKeepsContents(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        Block red = Recolour.sibling(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("blue_shulker_box")), DyeColor.RED);
        h.setBlock(pos, red);
        h.getBlockEntity(pos, ShulkerBoxBlockEntity.class).setItem(4, new ItemStack(Items.DIAMOND, 7));
        check(h, Recolour.repaint(h.getLevel(), h.absolutePos(pos), DyeColor.BLUE), "not repainted");
        h.assertBlockPresent(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("blue_shulker_box")), pos);
        equal(h, 7, h.getBlockEntity(pos, ShulkerBoxBlockEntity.class).getItem(4).getCount(), "diamonds kept");
        h.runAfterDelay(2, () -> {
            equal(h, 0, h.getEntities(EntityType.ITEM, pos, 4).size(), "items spilt");
            h.succeed();
        });
    }

    private static void paintbrush(GameTestHelper h) {
        BlockPos pos = new BlockPos(0, 2, 0);
        h.setBlock(pos, RustAndRebar.RUSTED_PLATING_STAIRS.get());
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack roller = new ItemStack(RustAndRebar.PAINT_ROLLER.get());
        roller.set(RustAndRebar.BRUSH_PAINT.get(), DyeColor.CYAN);
        player.setItemInHand(InteractionHand.MAIN_HAND, roller);
        roller.useOn(click(h, player, pos, Direction.UP));
        h.assertBlockProperty(pos, Paint.PROPERTY, Paint.CYAN);
        h.assertBlockProperty(pos, Paint.COAT, Paint.Coat.FRESH);
        h.succeed();
    }

    /** What a structure or schematic does when it is placed turned or mirrored: diagonals and open sides follow. */
    private static void turnsWithItsStructure(GameTestHelper h) {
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
