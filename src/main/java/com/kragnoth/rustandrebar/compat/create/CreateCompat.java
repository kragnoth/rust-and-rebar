package com.kragnoth.rustandrebar.compat.create;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.decoration.encasing.EncasingRegistry;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.content.fluids.pipes.StraightPipeBlockEntity;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedCogwheelBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedShaftBlock;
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
 * Rust & Rebar's machine blocks, registered only when Create (Create Reforged on 26.1.2)
 * is installed; nothing here is touched otherwise. A rusted fluid pipe, its sight-glass and concrete- and casing-encased
 * forms, shafts and cogwheels in rusted casing, a rusted mechanical pump and a shaft-driven inline pump. They are
 * Create's own pipe and pump classes underneath, so fluid, rotation and goggles all work the same; models and textures
 * are Rust & Rebar's.
 *
 * <p>{@link #init} is found by name (see {@code RustAndRebar.createCompat}), so the mod also builds without Create's jar.
 */
public final class CreateCompat {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RustAndRebar.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RustAndRebar.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RustAndRebar.MODID);

    private static BlockBehaviour.Properties pipeProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.COPPER).strength(1.5F, 6.0F)
                .requiresCorrectToolForDrops().noOcclusion();
    }

    public static final DeferredBlock<RustedFluidPipeBlock> PIPE = BLOCKS.registerBlock("rusted_fluid_pipe", RustedFluidPipeBlock::new,
            () -> pipeProps().forceSolidOff());
    public static final DeferredBlock<RustedGlassPipeBlock> GLASS_PIPE = BLOCKS.registerBlock("rusted_glass_fluid_pipe", RustedGlassPipeBlock::new,
            () -> pipeProps().forceSolidOff());
    public static final DeferredBlock<RustedEncasedPipeBlock> ENCASED_PIPE = BLOCKS.registerBlock("concrete_encased_fluid_pipe",
            p -> new RustedEncasedPipeBlock(p, () -> RustAndRebar.WEATHERED_CONCRETE.get()),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(2.0F, 6.0F)
                    .requiresCorrectToolForDrops().noOcclusion().isRedstoneConductor((state, level, pos) -> false));
    /** The same pipe run through a rusted casing instead (Rust & Rebar's casing block, a decorative block in its own right). */
    public static final DeferredBlock<RustedEncasedPipeBlock> CASING_ENCASED_PIPE = BLOCKS.registerBlock("rusted_casing_encased_fluid_pipe",
            p -> new RustedEncasedPipeBlock(p, () -> RustAndRebar.RUSTED_CASING.get()),
            () -> casingProps().isRedstoneConductor((state, level, pos) -> false));
    public static final DeferredBlock<RustedPumpBlock> PUMP = BLOCKS.registerBlock("rusted_mechanical_pump", RustedPumpBlock::new,
            () -> pipeProps().pushReaction(PushReaction.NORMAL));
    public static final DeferredBlock<RustedInlinePumpBlock> INLINE_PUMP = BLOCKS.registerBlock("rusted_inline_pump", RustedInlinePumpBlock::new,
            () -> pipeProps().pushReaction(PushReaction.NORMAL));

    // Create's block entities under types of our own, with only the renderers our blocks need. The flanges, drain collars
    // and junctions are in the block model (see client.RustedPipeModel).
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> PIPE_BE = BLOCK_ENTITIES.register("rusted_fluid_pipe",
            () -> new BlockEntityType<>((pos, state) -> new FluidPipeBlockEntity(CreateCompat.PIPE_BE.get(), pos, state), PIPE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StraightPipeBlockEntity>> GLASS_PIPE_BE = BLOCK_ENTITIES.register("rusted_glass_fluid_pipe",
            () -> new BlockEntityType<>((pos, state) -> new StraightPipeBlockEntity(CreateCompat.GLASS_PIPE_BE.get(), pos, state), GLASS_PIPE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> ENCASED_PIPE_BE = BLOCK_ENTITIES.register("rusted_encased_fluid_pipe",
            () -> new BlockEntityType<>((pos, state) -> new FluidPipeBlockEntity(CreateCompat.ENCASED_PIPE_BE.get(), pos, state),
                    ENCASED_PIPE.get(), CASING_ENCASED_PIPE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> PUMP_BE = BLOCK_ENTITIES.register("rusted_mechanical_pump",
            () -> new BlockEntityType<>((pos, state) -> new PumpBlockEntity(CreateCompat.PUMP_BE.get(), pos, state), PUMP.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> INLINE_PUMP_BE = BLOCK_ENTITIES.register("rusted_inline_pump",
            () -> new BlockEntityType<>((pos, state) -> new PumpBlockEntity(CreateCompat.INLINE_PUMP_BE.get(), pos, state), INLINE_PUMP.get()));

    // rusted casing on Create's own shafts and cogwheels, as andesite casing does: its encased blocks with our casing
    public static final DeferredBlock<EncasedShaftBlock> ENCASED_SHAFT = BLOCKS.registerBlock("rusted_encased_shaft",
            p -> new EncasedShaftBlock(p, () -> RustAndRebar.RUSTED_CASING.get()), CreateCompat::casingProps);
    public static final DeferredBlock<EncasedCogwheelBlock> ENCASED_COGWHEEL = BLOCKS.registerBlock("rusted_encased_cogwheel",
            p -> new EncasedCogwheelBlock(p, false, () -> RustAndRebar.RUSTED_CASING.get()), CreateCompat::casingProps);
    public static final DeferredBlock<EncasedCogwheelBlock> ENCASED_LARGE_COGWHEEL = BLOCKS.registerBlock("rusted_encased_large_cogwheel",
            p -> new EncasedCogwheelBlock(p, true, () -> RustAndRebar.RUSTED_CASING.get()), CreateCompat::casingProps);

    private static BlockBehaviour.Properties casingProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).sound(SoundType.METAL).strength(2.0F, 6.0F)
                .requiresCorrectToolForDrops().noOcclusion();
    }

    static {
        RustAndRebar.addToTab(ITEMS.registerSimpleBlockItem("rusted_fluid_pipe", PIPE));
        RustAndRebar.addToTab(ITEMS.registerSimpleBlockItem("rusted_mechanical_pump", PUMP));
        RustAndRebar.addToTab(ITEMS.registerSimpleBlockItem("rusted_inline_pump", INLINE_PUMP));
    }

    private CreateCompat() {}


    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(CreateCompat::addToBlockEntityTypes);
        modBus.addListener(CreateCompat::setup);
    }

    /** Our encased shafts and cogwheels use Create's own block entities, and so its rotation and renderers. */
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
            // both pumps load the network exactly as Create's pump does, read live, so a changed
            // stressValues config (server or player) applies to ours too
            DoubleSupplier createPump = () -> BlockStressValues.getImpact(AllBlocks.MECHANICAL_PUMP.get());
            BlockStressValues.IMPACTS.register(PUMP.get(), createPump);
            BlockStressValues.IMPACTS.register(INLINE_PUMP.get(), createPump);
        });
    }
}
