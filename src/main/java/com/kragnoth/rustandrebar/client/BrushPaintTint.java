package com.kragnoth.rustandrebar.client;

import com.kragnoth.rustandrebar.Paint;
import com.kragnoth.rustandrebar.PaintbrushItem;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The paint a brush or roller is loaded with, on its bristles or sleeve; {@code clean} is their colour without any. */
public record BrushPaintTint(int clean) implements ItemTintSource {
    public static final MapCodec<BrushPaintTint> CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(ExtraCodecs.RGB_COLOR_CODEC.fieldOf("clean").forGetter(BrushPaintTint::clean)).apply(i, BrushPaintTint::new));

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        DyeColor dye = PaintbrushItem.colour(stack);
        return ARGB.opaque(dye == null ? clean : Paint.of(dye).rgb());
    }

    @Override
    public MapCodec<BrushPaintTint> type() {
        return CODEC;
    }
}
