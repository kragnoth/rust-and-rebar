package com.kragnoth.rustandrebar.compat.create;

import com.kragnoth.rustandrebar.RustAndRebar;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import java.util.function.DoubleSupplier;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.decoration.encasing.EncasingRegistry;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedCogwheelBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedShaftBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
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
 * Rust & Rebar's Create blocks, registered only when Create is installed (nothing here is touched otherwise):
 * a rusted fluid pipe, its sight-glass and concrete- and casing-encased forms, Create's shafts and cogwheels in rusted casing, a rusted mechanical pump and a shaft-driven inline pump. They are Create's
 * own pipe and pump classes underneath, sharing Create's block entities, so fluid, rotation and goggles all work
 * the same; models and textures are Rust & Rebar's.
 */
public final class CreateCompat {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RustAndRebar.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RustAndRebar.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RustAndRebar.MODID);

    private static BlockBehaviour.Properties pipeProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).sound(SoundType.COPPER).strength(1.5F, 6.0F)
                .requiresCorrectToolForDrops().forceSolidOn().noOcclusion();
    }

    public static final DeferredBlock<RustedFluidPipeBlock> PIPE = BLOCKS.registerBlock("rusted_fluid_pipe", RustedFluidPipeBlock::new, pipeProps());
    public static final DeferredBlock<RustedGlassPipeBlock> GLASS_PIPE = BLOCKS.registerBlock("rusted_glass_fluid_pipe", RustedGlassPipeBlock::new,
            pipeProps().noOcclusion());
    public static final DeferredBlock<RustedEncasedPipeBlock> ENCASED_PIPE = BLOCKS.register("concrete_encased_fluid_pipe",
            () -> new RustedEncasedPipeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(2.0F, 6.0F)
                    .requiresCorrectToolForDrops().noOcclusion(), () -> RustAndRebar.WEATHERED_CONCRETE.get()));
    /** The same pipe run through a rusted casing instead (Rust & Rebar's casing block, a decorative block in its own right). */
    public static final DeferredBlock<RustedEncasedPipeBlock> CASING_ENCASED_PIPE = BLOCKS.register("rusted_casing_encased_fluid_pipe",
            () -> new RustedEncasedPipeBlock(casingProps(), () -> RustAndRebar.RUSTED_CASING.get()));
    public static final DeferredBlock<RustedPumpBlock> PUMP = BLOCKS.registerBlock("rusted_mechanical_pump", RustedPumpBlock::new,
            pipeProps().pushReaction(PushReaction.NORMAL));

    public static final DeferredBlock<RustedInlinePumpBlock> INLINE_PUMP = BLOCKS.registerBlock("rusted_inline_pump", RustedInlinePumpBlock::new,
            pipeProps().pushReaction(PushReaction.NORMAL));
    /** The inline pump's own block entity type: Create's pump block entity, but drawn with a shaft instead of a cog. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> INLINE_PUMP_BE = BLOCK_ENTITIES.register("rusted_inline_pump",
            () -> BlockEntityType.Builder.<PumpBlockEntity>of((pos, state) -> new PumpBlockEntity(CreateCompat.INLINE_PUMP_BE.get(), pos, state),
                    INLINE_PUMP.get()).build(null));

    // rusted casing on Create's own shafts and cogwheels, as andesite casing does: Create's encased blocks with our casing
    public static final DeferredBlock<EncasedShaftBlock> ENCASED_SHAFT = BLOCKS.register("rusted_encased_shaft",
            () -> new EncasedShaftBlock(casingProps(), () -> RustAndRebar.RUSTED_CASING.get()));
    public static final DeferredBlock<EncasedCogwheelBlock> ENCASED_COGWHEEL = BLOCKS.register("rusted_encased_cogwheel",
            () -> new EncasedCogwheelBlock(casingProps(), false, () -> RustAndRebar.RUSTED_CASING.get()));
    public static final DeferredBlock<EncasedCogwheelBlock> ENCASED_LARGE_COGWHEEL = BLOCKS.register("rusted_encased_large_cogwheel",
            () -> new EncasedCogwheelBlock(casingProps(), true, () -> RustAndRebar.RUSTED_CASING.get()));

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

    /** Our blocks use Create's own block entities (and so Create's fluid handling, renderers and goggles). */
    private static void addToBlockEntityTypes(BlockEntityTypeAddBlocksEvent event) {
        event.modify(AllBlockEntityTypes.FLUID_PIPE.get(), PIPE.get());
        event.modify(AllBlockEntityTypes.GLASS_FLUID_PIPE.get(), GLASS_PIPE.get());
        event.modify(AllBlockEntityTypes.ENCASED_FLUID_PIPE.get(), ENCASED_PIPE.get(), CASING_ENCASED_PIPE.get());
        event.modify(AllBlockEntityTypes.ENCASED_SHAFT.get(), ENCASED_SHAFT.get());
        event.modify(AllBlockEntityTypes.ENCASED_COGWHEEL.get(), ENCASED_COGWHEEL.get());
        event.modify(AllBlockEntityTypes.ENCASED_LARGE_COGWHEEL.get(), ENCASED_LARGE_COGWHEEL.get());
        event.modify(AllBlockEntityTypes.MECHANICAL_PUMP.get(), PUMP.get());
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
