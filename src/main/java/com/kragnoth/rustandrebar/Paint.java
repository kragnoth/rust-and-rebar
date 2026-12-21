package com.kragnoth.rustandrebar;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

/**
 * The coat of paint on a paintable block: none (bare rusted steel), or one of the 16 dye colours. The block's model
 * draws the paint as a second layer over the steel, cut away where the rust has eaten through it, and tinted with
 * {@link #rgb()}; so the rust and the panel seams stay what they were and only the paint changes colour.
 *
 * <p>The colours are industrial paints, not wool: safety yellow and orange, signal red, machinery blue and green,
 * slightly muted so they sit with the rest of the mod's weathered look.
 */
public enum Paint implements StringRepresentable {
    NONE(null, 0xFFFFFF),
    WHITE(DyeColor.WHITE, 0xE6E2D6),
    ORANGE(DyeColor.ORANGE, 0xD0742E),
    MAGENTA(DyeColor.MAGENTA, 0xA45293),
    LIGHT_BLUE(DyeColor.LIGHT_BLUE, 0x7AA2C2),
    YELLOW(DyeColor.YELLOW, 0xDCB032),
    LIME(DyeColor.LIME, 0x88AE4C),
    PINK(DyeColor.PINK, 0xD0909E),
    GRAY(DyeColor.GRAY, 0x66696A),
    LIGHT_GRAY(DyeColor.LIGHT_GRAY, 0xA6A6A0),
    CYAN(DyeColor.CYAN, 0x3A8A90),
    PURPLE(DyeColor.PURPLE, 0x6E4C92),
    BLUE(DyeColor.BLUE, 0x3C5494),
    BROWN(DyeColor.BROWN, 0x74503A),
    GREEN(DyeColor.GREEN, 0x4E6C3C),
    RED(DyeColor.RED, 0xA63A2E),
    BLACK(DyeColor.BLACK, 0x2E2E30);

    /** On every paintable block. */
    public static final EnumProperty<Paint> PROPERTY = EnumProperty.create("paint", Paint.class);
    /**
     * Beside it, the kind of coat: a fresh one (from a {@link PaintbrushItem paint roller}) covers the steel completely,
     * no rust showing; a weathered one (from a paintbrush) is old, chipped back to primer and stained where the rust
     * came through. An enum, not a boolean, so weathered is the first value and every block's default state has it.
     */
    public static final EnumProperty<Coat> COAT = EnumProperty.create("coat", Coat.class);

    public enum Coat implements StringRepresentable {
        WEATHERED, FRESH;

        @Override
        public String getSerializedName() {
            return this == FRESH ? "fresh" : "weathered";
        }
    }

    @Nullable
    private final DyeColor dye;
    private final int rgb;

    Paint(@Nullable DyeColor dye, int rgb) {
        this.dye = dye;
        this.rgb = rgb;
    }

    @Nullable
    public DyeColor dye() {
        return dye;
    }

    /** The paint's colour (the tint on the paint layer). */
    public int rgb() {
        return rgb;
    }

    public static Paint of(@Nullable DyeColor dye) {
        if (dye == null) {
            return NONE;
        }
        for (Paint p : values()) {
            if (p.dye == dye) {
                return p;
            }
        }
        return NONE;
    }

    @Override
    public String getSerializedName() {
        return dye == null ? "none" : dye.getSerializedName();
    }
}
