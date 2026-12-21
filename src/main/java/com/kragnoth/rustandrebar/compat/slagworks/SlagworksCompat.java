package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.kragnoth.slagworks.AllBlockEntityTypes;
import com.kragnoth.slagworks.AllBlocks;
import com.kragnoth.slagworks.api.stress.BlockStressValues;
import com.kragnoth.slagworks.content.decoration.encasing.EncasingRegistry;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pipes.StraightPipeBlockEntity;
import com.kragnoth.slagworks.content.fluids.pump.PumpBlockEntity;
import com.kragnoth.slagworks.content.kinetics.simpleRelays.encased.EncasedCogwheelBlock;
import com.kragnoth.slagworks.content.kinetics.simpleRelays.encased.EncasedShaftBlock;
import java.util.function.DoubleSupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Rust & Rebar's machine blocks, registered only when Slagworks (Kragnoth's 26.1.2 industry mod, built on Create's code)
 * is installed; nothing here is touched otherwise. A rusted fluid pipe, its sight-glass and concrete- and casing-encased
 * forms, shafts and cogwheels in rusted casing, a rusted mechanical pump and a shaft-driven inline pump. They are
 * Slagworks' own pipe and pump classes underneath, so fluid, rotation and goggles all work the same; models and textures
 * are Rust & Rebar's. On 1.21.1 the same blocks, under the same ids, are built on Create.
 *
 * <p>{@link #init} is found by name (see {@code RustAndRebar.compat}), so the mod also builds without Slagworks' jar.
 */
public final class SlagworksCompat {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RustAndRebar.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RustAndRebar.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RustAndRebar.MODID);

    private static BlockBehaviour.Properties pipeProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.COPPER).strength(1.5F, 6.0F)
                .requiresCorrectToolForDrops().forceSolidOn().noOcclusion();
    }

    public static final DeferredBlock<RustedFluidPipeBlock> PIPE = BLOCKS.registerBlock("rusted_fluid_pipe", RustedFluidPipeBlock::new,
            SlagworksCompat::pipeProps);
    public static final DeferredBlock<RustedGlassPipeBlock> GLASS_PIPE = BLOCKS.registerBlock("rusted_glass_fluid_pipe", RustedGlassPipeBlock::new,
            SlagworksCompat::pipeProps);
    public static final DeferredBlock<RustedEncasedPipeBlock> ENCASED_PIPE = BLOCKS.registerBlock("concrete_encased_fluid_pipe",
            p -> new RustedEncasedPipeBlock(p, () -> RustAndRebar.WEATHERED_CONCRETE.get()),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(2.0F, 6.0F)
                    .requiresCorrectToolForDrops().noOcclusion());
    /** The same pipe run through a rusted casing instead (Rust & Rebar's casing block, a decorative block in its own right). */
    public static final DeferredBlock<RustedEncasedPipeBlock> CASING_ENCASED_PIPE = BLOCKS.registerBlock("rusted_casing_encased_fluid_pipe",
            p -> new RustedEncasedPipeBlock(p, () -> RustAndRebar.RUSTED_CASING.get()), SlagworksCompat::casingProps);
    public static final DeferredBlock<RustedPumpBlock> PUMP = BLOCKS.registerBlock("rusted_mechanical_pump", RustedPumpBlock::new,
            () -> pipeProps().pushReaction(PushReaction.NORMAL));
    public static final DeferredBlock<RustedInlinePumpBlock> INLINE_PUMP = BLOCKS.registerBlock("rusted_inline_pump", RustedInlinePumpBlock::new,
            () -> pipeProps().pushReaction(PushReaction.NORMAL));

    // Slagworks' block entities under types of our own. Slagworks draws pipe flanges, drain collars and junctions from the
    // block entity's renderer (Create had them in the block model), so sharing its types would put its copper ones on our
    // pipes; ours have renderers that draw the rusted pieces instead (see client.RustedPipeParts).
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> PIPE_BE = BLOCK_ENTITIES.register("rusted_fluid_pipe",
            () -> new BlockEntityType<>((pos, state) -> new FluidPipeBlockEntity(SlagworksCompat.PIPE_BE.get(), pos, state), PIPE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StraightPipeBlockEntity>> GLASS_PIPE_BE = BLOCK_ENTITIES.register("rusted_glass_fluid_pipe",
            () -> new BlockEntityType<>((pos, state) -> new StraightPipeBlockEntity(SlagworksCompat.GLASS_PIPE_BE.get(), pos, state), GLASS_PIPE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> ENCASED_PIPE_BE = BLOCK_ENTITIES.register("rusted_encased_fluid_pipe",
            () -> new BlockEntityType<>((pos, state) -> new FluidPipeBlockEntity(SlagworksCompat.ENCASED_PIPE_BE.get(), pos, state),
                    ENCASED_PIPE.get(), CASING_ENCASED_PIPE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> PUMP_BE = BLOCK_ENTITIES.register("rusted_mechanical_pump",
            () -> new BlockEntityType<>((pos, state) -> new PumpBlockEntity(SlagworksCompat.PUMP_BE.get(), pos, state), PUMP.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> INLINE_PUMP_BE = BLOCK_ENTITIES.register("rusted_inline_pump",
            () -> new BlockEntityType<>((pos, state) -> new PumpBlockEntity(SlagworksCompat.INLINE_PUMP_BE.get(), pos, state), INLINE_PUMP.get()));

    // rusted casing on Slagworks' own shafts and cogwheels, as andesite casing does: its encased blocks with our casing
    public static final DeferredBlock<EncasedShaftBlock> ENCASED_SHAFT = BLOCKS.registerBlock("rusted_encased_shaft",
            p -> new EncasedShaftBlock(p, () -> RustAndRebar.RUSTED_CASING.get()), SlagworksCompat::casingProps);
    public static final DeferredBlock<EncasedCogwheelBlock> ENCASED_COGWHEEL = BLOCKS.registerBlock("rusted_encased_cogwheel",
            p -> new EncasedCogwheelBlock(p, false, () -> RustAndRebar.RUSTED_CASING.get()), SlagworksCompat::casingProps);
    public static final DeferredBlock<EncasedCogwheelBlock> ENCASED_LARGE_COGWHEEL = BLOCKS.registerBlock("rusted_encased_large_cogwheel",
            p -> new EncasedCogwheelBlock(p, true, () -> RustAndRebar.RUSTED_CASING.get()), SlagworksCompat::casingProps);

    private static BlockBehaviour.Properties casingProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).sound(SoundType.METAL).strength(2.0F, 6.0F)
                .requiresCorrectToolForDrops().noOcclusion();
    }

    static {
        RustAndRebar.addToTab(ITEMS.registerSimpleBlockItem("rusted_fluid_pipe", PIPE));
        RustAndRebar.addToTab(ITEMS.registerSimpleBlockItem("rusted_mechanical_pump", PUMP));
        RustAndRebar.addToTab(ITEMS.registerSimpleBlockItem("rusted_inline_pump", INLINE_PUMP));
    }

    private SlagworksCompat() {}


    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(SlagworksCompat::addToBlockEntityTypes);
        modBus.addListener(SlagworksCompat::setup);
    }

    /** Our encased shafts and cogwheels use Slagworks' own block entities, and so its rotation and renderers. */
    private static void addToBlockEntityTypes(BlockEntityTypeAddBlocksEvent event) {
        event.modify(AllBlockEntityTypes.ENCASED_SHAFT.get(), ENCASED_SHAFT.get());
        event.modify(AllBlockEntityTypes.ENCASED_COGWHEEL.get(), ENCASED_COGWHEEL.get());
        event.modify(AllBlockEntityTypes.ENCASED_LARGE_COGWHEEL.get(), ENCASED_LARGE_COGWHEEL.get());
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            EncasingRegistry.addVariant(PIPE.get(), ENCASED_PIPE.get());
            EncasingRegistry.addVariant(PIPE.get(), CASING_ENCASED_PIPE.get());
            EncasingRegistry.addVariant(AllBlocks.SHAFT.get(), ENCASED_SHAFT.get());
            EncasingRegistry.addVariant(AllBlocks.COGWHEEL.get(), ENCASED_COGWHEEL.get());
            EncasingRegistry.addVariant(AllBlocks.LARGE_COGWHEEL.get(), ENCASED_LARGE_COGWHEEL.get());
            // both pumps load the network exactly as Slagworks' pump does, read live, so a changed
            // stressValues config (server or player) applies to ours too
            DoubleSupplier slagworksPump = () -> BlockStressValues.getImpact(AllBlocks.MECHANICAL_PUMP.get());
            BlockStressValues.IMPACTS.register(PUMP.get(), slagworksPump);
            BlockStressValues.IMPACTS.register(INLINE_PUMP.get(), slagworksPump);
        });
    }
}
