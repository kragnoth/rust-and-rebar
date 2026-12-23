package com.kragnoth.rustandrebar;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Rust & Rebar: decorative rusted industrial blocks. Nothing here does anything but look the part. */
@Mod(RustAndRebar.MODID)
public class RustAndRebar {
    public static final String MODID = "rustandrebar";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /** What an oil drum item holds, and whether it's in bucket mode. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> FLUID = COMPONENTS.registerComponentType("fluid",
            b -> b.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BUCKET_MODE = COMPONENTS.registerComponentType("bucket_mode",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    /** The dye a paintbrush is loaded with (none: a clean brush, which scrubs paint off). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.world.item.DyeColor>> BRUSH_PAINT =
            COMPONENTS.registerComponentType("brush_paint", b -> b.persistent(net.minecraft.world.item.DyeColor.CODEC)
                    .networkSynchronized(net.minecraft.world.item.DyeColor.STREAM_CODEC));
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** Everything to show in the creative tab, in order. */
    private static final List<DeferredItem<? extends Item>> TAB_ORDER = new ArrayList<>();

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).instrument(NoteBlockInstrument.IRON_XYLOPHONE)
                .requiresCorrectToolForDrops().strength(4.0F, 6.0F).sound(SoundType.METAL);
    }

    private static BlockBehaviour.Properties seeThrough() {
        return metal().noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false);
    }

    /** A steel sash full of glass: breaks like glass, but it's steel, so it still drops itself. */
    private static BlockBehaviour.Properties window() {
        return seeThrough().strength(3.0F, 6.0F).sound(SoundType.GLASS);
    }

    private static BlockBehaviour.Properties concrete() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(SoundType.STONE);
    }

    /** For the optional Create and Slagworks blocks: put an item in the creative tab. */
    public static <I extends Item> DeferredItem<I> addToTab(DeferredItem<I> item) {
        TAB_ORDER.add(item);
        return item;
    }

    private static <I extends Item> DeferredItem<I> tabbed(DeferredItem<I> item) {
        TAB_ORDER.add(item);
        return item;
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Function<BlockBehaviour.Properties, B> factory, BlockBehaviour.Properties props) {
        DeferredBlock<B> b = BLOCKS.registerBlock(name, factory, () -> props);
        TAB_ORDER.add(ITEMS.registerSimpleBlockItem(name, b));
        return b;
    }

    private static DeferredBlock<StairBlock> stairs(String name, DeferredBlock<? extends Block> base, BlockBehaviour.Properties props) {
        DeferredBlock<StairBlock> b = BLOCKS.registerBlock(name, p -> new StairBlock(base.get().defaultBlockState(), p), () -> props);
        TAB_ORDER.add(ITEMS.registerSimpleBlockItem(name, b));
        return b;
    }

    private static DeferredBlock<WallBlock> wall(String name, BlockBehaviour.Properties props) {
        return block(name, WallBlock::new, props);
    }

    private static DeferredBlock<SlabBlock> slab(String name, BlockBehaviour.Properties props) {
        return block(name, SlabBlock::new, props);
    }

    /** Blocks that take paint from a paintbrush (they have {@link Paint#PROPERTY}; the client tints their paint layer). */
    public static final List<DeferredBlock<? extends Block>> PAINTABLE = new ArrayList<>();

    private static <B extends Block> DeferredBlock<B> paintable(DeferredBlock<B> block) {
        PAINTABLE.add(block);
        return block;
    }

    private static DeferredBlock<StairBlock> paintableStairs(String name, DeferredBlock<? extends Block> base, BlockBehaviour.Properties props) {
        DeferredBlock<StairBlock> b = BLOCKS.registerBlock(name, p -> new PaintableStairBlock(base.get().defaultBlockState(), p), () -> props);
        TAB_ORDER.add(ITEMS.registerSimpleBlockItem(name, b));
        return paintable(b);
    }

    // rusted plating family (paintable)
    public static final DeferredBlock<Block> RUSTED_PLATING = paintable(block("rusted_plating", PaintableBlock::new, metal()));
    public static final DeferredBlock<StairBlock> RUSTED_PLATING_STAIRS = paintableStairs("rusted_plating_stairs", RUSTED_PLATING, metal());
    public static final DeferredBlock<SlabBlock> RUSTED_PLATING_SLAB = paintable(block("rusted_plating_slab", PaintableSlabBlock::new, metal()));
    public static final DeferredBlock<WallBlock> RUSTED_PLATING_WALL = paintable(block("rusted_plating_wall", PaintableWallBlock::new, metal()));
    public static final DeferredBlock<Block> RIVETED_RUSTED_PLATING = paintable(block("riveted_rusted_plating", PaintableBlock::new, metal()));
    public static final DeferredBlock<StairBlock> RIVETED_RUSTED_PLATING_STAIRS = paintableStairs("riveted_rusted_plating_stairs", RIVETED_RUSTED_PLATING, metal());
    public static final DeferredBlock<SlabBlock> RIVETED_RUSTED_PLATING_SLAB = paintable(block("riveted_rusted_plating_slab", PaintableSlabBlock::new, metal()));
    public static final DeferredBlock<WallBlock> RIVETED_RUSTED_PLATING_WALL = paintable(block("riveted_rusted_plating_wall", PaintableWallBlock::new, metal()));
    /** Riveted plating in an angle-iron frame; neighbouring casings merge into one framed panel. With Create or Slagworks it also encases. */
    public static final DeferredBlock<Block> RUSTED_CASING = paintable(block("rusted_casing", PaintableBlock::new, metal()));
    /** Scrap plate cut into strips and riveted together. */
    public static final DeferredBlock<Block> SALVAGED_STEEL_PLANKS = block("salvaged_steel_planks", Block::new, metal());
    /** A welded box-section post; */
    public static final DeferredBlock<RotatedPillarBlock> SALVAGED_STEEL_BLOCK = block("salvaged_steel_block", RotatedPillarBlock::new, metal());
    public static final DeferredBlock<Block> CORRUGATED_RUSTED_METAL = paintable(block("corrugated_rusted_metal", PaintableBlock::new, metal()));
    public static final DeferredBlock<StairBlock> CORRUGATED_RUSTED_METAL_STAIRS = paintableStairs("corrugated_rusted_metal_stairs", CORRUGATED_RUSTED_METAL, metal());
    public static final DeferredBlock<SlabBlock> CORRUGATED_RUSTED_METAL_SLAB = paintable(block("corrugated_rusted_metal_slab", PaintableSlabBlock::new, metal()));
    public static final DeferredBlock<SheetBlock> CORRUGATED_SHEET = paintable(block("corrugated_sheet", PaintableSheetBlock::new, seeThrough()));
    /** Diamond tread plate: raised lentils, worn bright where people walk. One big sheet across a floor. */
    public static final DeferredBlock<Block> TREAD_PLATE = paintable(block("tread_plate", PaintableBlock::new, metal()));
    public static final DeferredBlock<StairBlock> TREAD_PLATE_STAIRS = paintableStairs("tread_plate_stairs", TREAD_PLATE, metal());
    public static final DeferredBlock<SlabBlock> TREAD_PLATE_SLAB = paintable(block("tread_plate_slab", PaintableSlabBlock::new, metal()));

    // grates, catwalks, bars
    public static final DeferredBlock<Block> RUSTED_GRATE = paintable(block("rusted_grate", PaintableBlock::new, seeThrough()));
    public static final DeferredBlock<StairBlock> RUSTED_GRATE_STAIRS = paintableStairs("rusted_grate_stairs", RUSTED_GRATE, seeThrough());
    public static final DeferredBlock<SlabBlock> RUSTED_GRATE_SLAB = paintable(block("rusted_grate_slab", PaintableSlabBlock::new, seeThrough()));
    public static final DeferredBlock<ThinFloorBlock> RUSTED_CATWALK = paintable(block("rusted_catwalk", PaintableThinFloorBlock::new, seeThrough()));
    public static final DeferredBlock<RailingBlock> RUSTED_RAILING = paintable(block("rusted_railing", RailingBlock::new, seeThrough()));
    /** The water towers' deck railing as a block (hair-thin posts and rails), in the towers' own girder steel... */
    public static final DeferredBlock<RailingBlock> RUSTED_GUARDRAIL = paintable(block("rusted_guardrail", RailingBlock::new, seeThrough()));
    /** ...and in plating, to sit with {@link #RUSTED_RAILING}. Both take paint like every other rusted block. */
    public static final DeferredBlock<RailingBlock> RUSTED_PLATING_GUARDRAIL = paintable(block("rusted_plating_guardrail", RailingBlock::new, seeThrough()));
    public static final DeferredBlock<IronBarsBlock> RUSTED_BARS = block("rusted_bars", IronBarsBlock::new, seeThrough());
    /** Steel-framed factory windows of grimy glass; they join like glass panes. */
    public static final DeferredBlock<IronBarsBlock> STEEL_FACTORY_WINDOW = block("steel_factory_window", IronBarsBlock::new, window());
    public static final DeferredBlock<IronBarsBlock> BROKEN_FACTORY_WINDOW = block("broken_factory_window", IronBarsBlock::new, window());

    // doors and hatches: steel, but opened by hand (and by wind charges), with iron door sounds
    public static final BlockSetType RUSTED_STEEL = BlockSetType.register(new BlockSetType(MODID + ":rusted_steel", true, true, false,
            BlockSetType.PressurePlateSensitivity.EVERYTHING, SoundType.METAL, SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));

    private static BlockBehaviour.Properties door() {
        return metal().strength(5.0F, 6.0F).noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties hatch() {
        return metal().strength(5.0F, 6.0F).noOcclusion().isValidSpawn((st, l, p, e) -> false);
    }

    /** A riveted steel door with a wired vision panel; opens by hand or redstone. */
    public static final DeferredBlock<DoorBlock> RUSTED_STEEL_DOOR = BLOCKS.registerBlock("rusted_steel_door",
            p -> new DoorBlock(RUSTED_STEEL, p), RustAndRebar::door);
    public static final DeferredItem<DoubleHighBlockItem> RUSTED_STEEL_DOOR_ITEM = tabbed(ITEMS.registerItem("rusted_steel_door",
            p -> new DoubleHighBlockItem(RUSTED_STEEL_DOOR.get(), p.useBlockDescriptionPrefix())));
    public static final DeferredBlock<TrapDoorBlock> RUSTED_HATCH = block("rusted_hatch", p -> new TrapDoorBlock(RUSTED_STEEL, p), hatch());
    public static final DeferredBlock<TrapDoorBlock> RUSTED_GRATE_HATCH = block("rusted_grate_hatch", p -> new TrapDoorBlock(RUSTED_STEEL, p),
            hatch().isViewBlocking((st, l, p) -> false).isSuffocating((st, l, p) -> false).isRedstoneConductor((st, l, p) -> false));
    /** A round cast-iron lid in its frame: a trapdoor, so it lifts open over a shaft. */
    public static final DeferredBlock<TrapDoorBlock> MANHOLE_COVER = block("manhole_cover", p -> new TrapDoorBlock(RUSTED_STEEL, p), hatch());

    // rebar
    public static final DeferredBlock<IronBarsBlock> REBAR_MESH = block("rebar_mesh", IronBarsBlock::new, seeThrough());
    public static final DeferredBlock<Block> REBAR_CAGE = block("rebar_cage", Block::new, seeThrough());
    public static final DeferredBlock<ThinFloorBlock> REBAR_FLOOR = block("rebar_floor", ThinFloorBlock::new, seeThrough());
    public static final DeferredBlock<RotatedPillarBlock> REBAR_BUNDLE = block("rebar_bundle", RotatedPillarBlock::new, metal());
    public static final DeferredBlock<Block> REBAR_CONCRETE = block("rebar_concrete", Block::new, concrete());
    public static final DeferredBlock<StairBlock> REBAR_CONCRETE_STAIRS = stairs("rebar_concrete_stairs", REBAR_CONCRETE, concrete());
    public static final DeferredBlock<SlabBlock> REBAR_CONCRETE_SLAB = slab("rebar_concrete_slab", concrete());
    public static final DeferredBlock<WallBlock> REBAR_CONCRETE_WALL = wall("rebar_concrete_wall", concrete());

    // girders and trusses
    public static final DeferredBlock<GirderBlock> RUSTED_GIRDER = paintable(block("rusted_girder", GirderBlock::new, seeThrough()));
    public static final DeferredBlock<BeamBlock> RUSTED_BEAM = paintable(block("rusted_beam", BeamBlock::new, seeThrough()));
    public static final DeferredBlock<Block> RUSTED_TRUSS = block("rusted_truss", Block::new, seeThrough());
    /** The foot of a girder column: concrete plinth, bolted base plate, the girder rising out of it. */
    public static final DeferredBlock<BasePlateBlock> GIRDER_BASE_PLATE = paintable(block("girder_base_plate", BasePlateBlock::new, seeThrough()));
    public static final DeferredBlock<BracingBlock> RUSTED_BRACING = paintable(block("rusted_bracing", BracingBlock::new, seeThrough()));
    public static final DeferredBlock<PurlinBlock> RUSTED_PURLIN = paintable(block("rusted_purlin", PurlinBlock::new, seeThrough()));

    // pipes, drums, masts, ladders
    public static final DeferredBlock<RustedPipeBlock> RUSTED_PIPE = paintable(block("rusted_pipe", RustedPipeBlock::new, seeThrough()));
    public static final DeferredBlock<RustedValveBlock> RUSTED_PIPE_VALVE = paintable(block("rusted_pipe_valve", RustedValveBlock::new, seeThrough()));
    public static final DeferredBlock<DrumBlock> RUSTED_DRUM = BLOCKS.registerBlock("rusted_drum", DrumBlock::new, RustAndRebar::seeThrough);
    public static final DeferredItem<DrumItem> RUSTED_DRUM_ITEM = tabbed(ITEMS.registerItem("rusted_drum",
            p -> new DrumItem(RUSTED_DRUM.get(), p.stacksTo(16).useBlockDescriptionPrefix())));
    public static final DeferredBlock<TarDrumBlock> TAR_DRUM = block("tar_leaking_drum", TarDrumBlock::new, seeThrough());
    // painted and rusted-through plating, brick, firebrick, breeze block
    private static BlockBehaviour.Properties brick(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(2.0F, 6.0F).sound(SoundType.STONE);
    }

    public static final DeferredBlock<Block> RED_OXIDE_PLATING = block("red_oxide_plating", Block::new, metal().mapColor(MapColor.COLOR_RED));
    public static final DeferredBlock<StairBlock> RED_OXIDE_PLATING_STAIRS = stairs("red_oxide_plating_stairs", RED_OXIDE_PLATING, metal().mapColor(MapColor.COLOR_RED));
    public static final DeferredBlock<SlabBlock> RED_OXIDE_PLATING_SLAB = slab("red_oxide_plating_slab", metal().mapColor(MapColor.COLOR_RED));
    public static final DeferredBlock<WallBlock> RED_OXIDE_PLATING_WALL = wall("red_oxide_plating_wall", metal().mapColor(MapColor.COLOR_RED));
    public static final DeferredBlock<Block> OLIVE_DRAB_PLATING = block("olive_drab_plating", Block::new, metal().mapColor(MapColor.COLOR_GREEN));
    public static final DeferredBlock<StairBlock> OLIVE_DRAB_PLATING_STAIRS = stairs("olive_drab_plating_stairs", OLIVE_DRAB_PLATING, metal().mapColor(MapColor.COLOR_GREEN));
    public static final DeferredBlock<SlabBlock> OLIVE_DRAB_PLATING_SLAB = slab("olive_drab_plating_slab", metal().mapColor(MapColor.COLOR_GREEN));
    public static final DeferredBlock<WallBlock> OLIVE_DRAB_PLATING_WALL = wall("olive_drab_plating_wall", metal().mapColor(MapColor.COLOR_GREEN));
    public static final DeferredBlock<Block> INDUSTRIAL_BLUE_PLATING = block("industrial_blue_plating", Block::new, metal().mapColor(MapColor.COLOR_BLUE));
    public static final DeferredBlock<StairBlock> INDUSTRIAL_BLUE_PLATING_STAIRS = stairs("industrial_blue_plating_stairs", INDUSTRIAL_BLUE_PLATING, metal().mapColor(MapColor.COLOR_BLUE));
    public static final DeferredBlock<SlabBlock> INDUSTRIAL_BLUE_PLATING_SLAB = slab("industrial_blue_plating_slab", metal().mapColor(MapColor.COLOR_BLUE));
    public static final DeferredBlock<WallBlock> INDUSTRIAL_BLUE_PLATING_WALL = wall("industrial_blue_plating_wall", metal().mapColor(MapColor.COLOR_BLUE));
    /** Plating eaten into ragged holes: see-through. */
    public static final DeferredBlock<Block> RUST_THROUGH_PLATING = block("rust_through_plating", Block::new, seeThrough());
    public static final DeferredBlock<Block> SOOTY_BRICK = block("sooty_brick", Block::new, brick(MapColor.COLOR_RED));
    public static final DeferredBlock<StairBlock> SOOTY_BRICK_STAIRS = stairs("sooty_brick_stairs", SOOTY_BRICK, brick(MapColor.COLOR_RED));
    public static final DeferredBlock<SlabBlock> SOOTY_BRICK_SLAB = slab("sooty_brick_slab", brick(MapColor.COLOR_RED));
    public static final DeferredBlock<WallBlock> SOOTY_BRICK_WALL = wall("sooty_brick_wall", brick(MapColor.COLOR_RED));
    public static final DeferredBlock<Block> FIREBRICK = block("firebrick", Block::new, brick(MapColor.SAND));
    public static final DeferredBlock<StairBlock> FIREBRICK_STAIRS = stairs("firebrick_stairs", FIREBRICK, brick(MapColor.SAND));
    public static final DeferredBlock<SlabBlock> FIREBRICK_SLAB = slab("firebrick_slab", brick(MapColor.SAND));
    public static final DeferredBlock<WallBlock> FIREBRICK_WALL = wall("firebrick_wall", brick(MapColor.SAND));
    public static final DeferredBlock<Block> BREEZE_BLOCK = block("breeze_block", Block::new, concrete());
    public static final DeferredBlock<StairBlock> BREEZE_BLOCK_STAIRS = stairs("breeze_block_stairs", BREEZE_BLOCK, concrete());
    public static final DeferredBlock<SlabBlock> BREEZE_BLOCK_SLAB = slab("breeze_block_slab", concrete());
    public static final DeferredBlock<WallBlock> BREEZE_BLOCK_WALL = wall("breeze_block_wall", concrete());
    /** A cast concrete grille, openings right through it: see-through front to back. */
    public static final DeferredBlock<ScreenBlock> BREEZE_SCREEN_BLOCK = block("breeze_screen_block", ScreenBlock::new,
            concrete().noOcclusion().isViewBlocking((st, l, p) -> false).isSuffocating((st, l, p) -> false).isRedstoneConductor((st, l, p) -> false));

    // crates and shipping containers
    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F)
                .sound(SoundType.WOOD).ignitedByLava();
    }

    public static final DeferredBlock<CrateBlock> WEATHERED_WOODEN_CRATE = block("weathered_wooden_crate", p -> new CrateBlock(p, true), wood());
    public static final DeferredBlock<CrateBlock> ROTTING_WOODEN_CRATE = block("rotting_wooden_crate", p -> new CrateBlock(p, true),
            wood().strength(1.5F, 2.0F));
    public static final DeferredBlock<CrateBlock> RUSTED_STEEL_CRATE = block("rusted_steel_crate", p -> new CrateBlock(p, false), metal());
    public static final DeferredBlock<CrateBlock> WIRE_MESH_CRATE = block("wire_mesh_crate", p -> new CrateBlock(p, false), seeThrough());
    public static final List<DeferredBlock<ContainerBlock>> CONTAINER_WALLS = new ArrayList<>();
    public static final List<DeferredBlock<ContainerDoorsBlock>> CONTAINER_DOORS = new ArrayList<>();

    static {
        for (String finish : List.of("red", "blue", "green", "bare")) {
            MapColor map = switch (finish) {
                case "red" -> MapColor.COLOR_RED;
                case "blue" -> MapColor.COLOR_BLUE;
                case "green" -> MapColor.COLOR_GREEN;
                default -> MapColor.TERRACOTTA_ORANGE;
            };
            CONTAINER_WALLS.add(block(finish + "_container_wall", p -> new ContainerBlock(p, finish), metal().mapColor(map).strength(5.0F, 6.0F)));
            CONTAINER_DOORS.add(block(finish + "_container_doors", p -> new ContainerDoorsBlock(p, finish),
                    metal().mapColor(map).strength(5.0F, 6.0F).noOcclusion()));
        }
    }

    public static final DeferredBlock<BurningBarrelBlock> BURNING_BARREL = block("burning_barrel", BurningBarrelBlock::new,
            seeThrough().lightLevel(st -> st.getValue(BurningBarrelBlock.LIT) ? 15 : 0));
    public static final DeferredBlock<LatticeMastBlock> LATTICE_MAST = block("rusted_lattice_mast", LatticeMastBlock::new, seeThrough());
    public static final DeferredBlock<MastLampBlock> MAST_LAMP = block("mast_warning_lamp", MastLampBlock::new, seeThrough().lightLevel(s -> 10));
    public static final DeferredBlock<RustedLadderBlock> RUNG_LADDER = block("rusted_rung_ladder", p -> new RustedLadderBlock(p, false), seeThrough());
    public static final DeferredBlock<RustedLadderBlock> CAGED_LADDER = block("caged_rusted_ladder", p -> new RustedLadderBlock(p, true), seeThrough());

    /** A block of a tank raised by the Boilermaker's Wrench (no item of its own). */
    public static final DeferredBlock<TankBlock> TANK = BLOCKS.registerBlock("rusted_tank", TankBlock::new,
            () -> metal().noOcclusion().isViewBlocking((st, l, p) -> false).isSuffocating((st, l, p) -> false).isRedstoneConductor((st, l, p) -> false)
                    .strength(4.0F, 1200.0F).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BoilermakerWrenchItem> BOILERMAKER_WRENCH = tabbed(ITEMS.registerItem("boilermaker_wrench",
            p -> new BoilermakerWrenchItem(p.stacksTo(1))));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TankBlockEntity>> TANK_BE = BLOCK_ENTITIES.register("tank",
            () -> new BlockEntityType<>(TankBlockEntity::new, TANK.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DrumBlockEntity>> DRUM_BE = BLOCK_ENTITIES.register("drum",
            () -> new BlockEntityType<>(DrumBlockEntity::new, RUSTED_DRUM.get()));

    // weathered concrete, bund wall, hazard plating, fences and lamps
    public static final DeferredBlock<Block> WEATHERED_CONCRETE = block("weathered_concrete", Block::new, concrete());
    public static final DeferredBlock<StairBlock> WEATHERED_CONCRETE_STAIRS = stairs("weathered_concrete_stairs", WEATHERED_CONCRETE, concrete());
    public static final DeferredBlock<SlabBlock> WEATHERED_CONCRETE_SLAB = slab("weathered_concrete_slab", concrete());
    public static final DeferredBlock<WallBlock> WEATHERED_CONCRETE_WALL = wall("weathered_concrete_wall", concrete());
    public static final DeferredBlock<BundWallBlock> BUND_WALL = block("bund_wall", BundWallBlock::new, concrete().forceSolidOn());
    public static final DeferredBlock<Block> HAZARD_PLATING = block("hazard_plating", Block::new, metal());
    public static final DeferredBlock<StairBlock> HAZARD_PLATING_STAIRS = stairs("hazard_plating_stairs", HAZARD_PLATING, metal());
    public static final DeferredBlock<SlabBlock> HAZARD_PLATING_SLAB = slab("hazard_plating_slab", metal());
    public static final DeferredBlock<SheetBlock> HAZARD_PLATE = block("hazard_plate", SheetBlock::new, seeThrough());
    public static final DeferredBlock<ChainLinkFenceBlock> CHAIN_LINK_FENCE = block("chain_link_fence", ChainLinkFenceBlock::new, seeThrough().strength(3.0F, 6.0F));
    public static final DeferredBlock<ChainLinkGateBlock> CHAIN_LINK_GATE = block("chain_link_gate", ChainLinkGateBlock::new, seeThrough().strength(3.0F, 6.0F));
    public static final DeferredBlock<BarbedWireBlock> BARBED_WIRE = block("barbed_wire", BarbedWireBlock::new,
            seeThrough().noCollision().strength(2.0F, 4.0F));
    public static final DeferredBlock<BarbedTopperBlock> BARBED_TOPPER = block("barbed_wire_topper", BarbedTopperBlock::new,
            seeThrough().strength(2.0F, 4.0F));
    public static final DeferredBlock<CagedLampBlock> CAGED_LAMP = block("caged_lamp", CagedLampBlock::new,
            seeThrough().strength(1.5F, 3.0F).lightLevel(st -> st.getValue(CagedLampBlock.LIT) ? 14 : 0));
    public static final DeferredBlock<HangingBulbBlock> HANGING_BULB = block("hanging_bulb", HangingBulbBlock::new,
            seeThrough().strength(1.0F, 2.0F).lightLevel(st -> st.getValue(HangingBulbBlock.LIT) ? 12 : 0));

    // lights
    public static final DeferredBlock<FloodlightBlock> SODIUM_FLOODLIGHT = block("sodium_floodlight", FloodlightBlock::new,
            seeThrough().strength(1.5F, 3.0F).lightLevel(st -> st.getValue(FloodlightBlock.LIT) ? 15 : 0));
    public static final DeferredBlock<TubeLightBlock> FLUORESCENT_BATTEN = block("fluorescent_batten", TubeLightBlock::new,
            seeThrough().strength(1.0F, 2.0F).sound(SoundType.GLASS).lightLevel(TubeLightBlock::light));
    public static final DeferredBlock<AmberBeaconBlock> AMBER_BEACON = block("amber_beacon", AmberBeaconBlock::new,
            seeThrough().strength(1.0F, 2.0F).lightLevel(st -> st.getValue(AmberBeaconBlock.LIT) ? 10 : 0));

    // props
    public static final DeferredBlock<StackBlock> GAS_CYLINDERS = block("gas_cylinders", p -> new StackBlock(p, 3, 0, 2), seeThrough().strength(2.0F, 4.0F));
    public static final DeferredBlock<PalletBlock> WOODEN_PALLET = block("wooden_pallet", PalletBlock::new, wood().noOcclusion());
    public static final DeferredBlock<PuddleBlock> OIL_PUDDLE = block("oil_puddle", PuddleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instabreak().noCollision().noOcclusion().sound(SoundType.HONEY_BLOCK)
                    .replaceable().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<SheetBlock> SIGN_HIGH_VOLTAGE = block("sign_high_voltage", SheetBlock::new, seeThrough().strength(1.0F, 2.0F));
    public static final DeferredBlock<SheetBlock> SIGN_FLAMMABLE = block("sign_flammable", SheetBlock::new, seeThrough().strength(1.0F, 2.0F));
    public static final DeferredBlock<SheetBlock> SIGN_NO_ENTRY = block("sign_no_entry", SheetBlock::new, seeThrough().strength(1.0F, 2.0F));
    public static final DeferredBlock<SheetBlock> SIGN_DANGER = block("sign_danger", SheetBlock::new, seeThrough().strength(1.0F, 2.0F));
    public static final DeferredBlock<HangingPropBlock> CRANE_HOOK = block("crane_hook", HangingPropBlock::new, seeThrough());
    public static final DeferredBlock<HangingPropBlock> PULLEY_BLOCK = block("pulley_block", HangingPropBlock::new, seeThrough());

    public static final DeferredItem<Item> RUSTED_REBAR = registerItem("rusted_rebar");
    /** Paints paintable blocks; see {@link PaintbrushItem}. */
    public static final DeferredItem<PaintbrushItem> PAINTBRUSH = tabbed(ITEMS.registerItem("paintbrush",
            p -> new PaintbrushItem(p.stacksTo(1), false)));
    /** Rolls on a fresh, full coat of paint; see {@link PaintbrushItem}. */
    public static final DeferredItem<PaintbrushItem> PAINT_ROLLER = tabbed(ITEMS.registerItem("paint_roller",
            p -> new PaintbrushItem(p.stacksTo(1), true)));

    private static DeferredItem<Item> registerItem(String name) {
        DeferredItem<Item> item = ITEMS.registerSimpleItem(name);
        TAB_ORDER.add(0, item);
        return item;
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.rustandrebar"))
            .icon(() -> new ItemStack(REBAR_MESH.get()))
            .displayItems((params, output) -> TAB_ORDER.forEach(i -> output.accept(i.get())))
            .build());

    public RustAndRebar(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(RustAndRebar::capabilities);
        // pipes and pumps in rusted steel, only with Create or Slagworks installed
        compat("compat.slagworks.SlagworksCompat", "compat.create.CreateCompat", modBus);
    }

    /**
     * Runs {@code init(modBus)} of the compat class for Create (the 26.1.2 port, Creating Minimalism) or Slagworks, whichever
     * is installed; Create if both are, as the blocks have the same ids either way. By name, because a build made without
     * a mod's jar leaves its classes out (see build.gradle).
     */
    public static void compat(String forSlagworks, String forCreate, IEventBus modBus) {
        boolean create = ModList.get().isLoaded("create");
        if (!create && !ModList.get().isLoaded("slagworks")) {
            return;
        }
        try {
            Class.forName("com.kragnoth.rustandrebar." + (create ? forCreate : forSlagworks)).getMethod("init", IEventBus.class).invoke(null, modBus);
        } catch (ClassNotFoundException e) {
            LogUtils.getLogger().warn("{} is installed, but this build of Rust & Rebar was made without its blocks for it", create ? "Create" : "Slagworks");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Rust & Rebar's " + (create ? "Create" : "Slagworks") + " blocks failed to set up", e);
        }
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, DRUM_BE.get(), (be, side) -> be.tank());
        // every block of a tank hands out the controller's tank
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, be, side) -> TankBlock.tankAt(level, pos, state), TANK.get());
        event.registerItem(Capabilities.Fluid.ITEM, (stack, access) -> new DrumItem.Handler(access), RUSTED_DRUM_ITEM.get());
    }
}
