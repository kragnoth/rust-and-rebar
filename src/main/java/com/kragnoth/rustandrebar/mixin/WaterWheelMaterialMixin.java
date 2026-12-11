package com.kragnoth.rustandrebar.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets Create 6.0.10's water wheels take Salvaged Steel Planks without putting them in vanilla's planks tag (which
 * would also make them axe-mineable and count them as wood to other mods).
 *
 * <p>Create 6.0.10 checks a material with {@code material.is(BlockTags.PLANKS)}; its next versions check their own
 * {@code create:water_wheel_planks} tag instead, which we already fill. This wraps that one planks check so it
 * also passes for anything in {@code create:water_wheel_planks}, and nothing else changes.
 *
 * <p>Built to get out of the way: {@code @Pseudo}, so without Create the target simply never loads; every
 * injector is optional ({@code require = 0}, and the config is not required), so once Create stops calling the
 * planks check the wrap finds nothing to wrap and does nothing, and the tag works on its own. A wrap chains with
 * any other mod's wrap of the same call, rather than replacing it.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity")
public abstract class WaterWheelMaterialMixin {
    private static final TagKey<Block> WHEEL_PLANKS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("create", "water_wheel_planks"));

    @WrapOperation(method = "applyMaterialIfValid", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean rustandrebar$alsoWheelPlanks(BlockState state, TagKey<Block> tag, Operation<Boolean> original) {
        return original.call(state, tag) || (tag == BlockTags.PLANKS && state.is(WHEEL_PLANKS));
    }
}
