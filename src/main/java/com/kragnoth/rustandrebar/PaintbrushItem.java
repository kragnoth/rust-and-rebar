package com.kragnoth.rustandrebar;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A paintbrush: a vanilla brush with a longer handle. Craft it with a dye to load it with that colour, then
 * right-click any paintable block to paint it, or any block that comes in the 16 dye colours (wool, beds, concrete,
 * glass, banners, shulker boxes, other mods' dyed blocks) to repaint it in the brush's colour ({@link Recolour}).
 * A clean brush (fresh, or rinsed in a water bucket) scrubs the paint off our own blocks, down to the rusted steel.
 * It never runs dry.
 *
 * <p>The paint roller is the same tool for a fresh coat: rolled on solid, no rust showing through. Painting over a
 * block with the other tool swaps one finish for the other.
 */
public class PaintbrushItem extends Item {
    /** A paint roller: a fresh, full coat. A brush: old, weathered paint. */
    private final boolean fresh;

    public PaintbrushItem(Properties properties, boolean fresh) {
        super(properties);
        this.fresh = fresh;
    }

    public boolean fresh() {
        return fresh;
    }

    @Nullable
    public static DyeColor colour(ItemStack stack) {
        return stack.get(RustAndRebar.BRUSH_PAINT.get());
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        DyeColor dye = colour(ctx.getItemInHand());
        if (ctx.getPlayer() != null && !ctx.getPlayer().mayUseItemAt(pos, ctx.getClickedFace(), ctx.getItemInHand())) {
            return InteractionResult.PASS;
        }
        if (state.hasProperty(Paint.PROPERTY)) {
            // our own paintable blocks: a coat of paint over the steel
            Paint paint = Paint.of(dye);
            Paint.Coat coat = paint != Paint.NONE && fresh ? Paint.Coat.FRESH : Paint.Coat.WEATHERED;
            if (state.getValue(Paint.PROPERTY) == paint && state.getValue(Paint.COAT) == coat) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide) {
                splash(level, ctx.getClickLocation(), ctx.getClickedFace(), paint == Paint.NONE ? state.getValue(Paint.PROPERTY) : paint);
            } else {
                level.setBlock(pos, state.setValue(Paint.PROPERTY, paint).setValue(Paint.COAT, coat), 3);
                painted(ctx, pos, paint == Paint.NONE);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // anything that comes in the 16 dye colours (wool, beds, concrete, glass...): swapped for its sibling
        if (dye == null || Recolour.sibling(state.getBlock(), dye) == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            splash(level, ctx.getClickLocation(), ctx.getClickedFace(), Paint.of(dye));
        } else if (Recolour.repaint(level, pos, dye)) {
            painted(ctx, pos, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void painted(UseOnContext ctx, BlockPos pos, boolean scrubbed) {
        Level level = ctx.getLevel();
        level.playSound(null, pos, scrubbed ? SoundEvents.BRUSH_GRAVEL : SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 1.0F,
                0.9F + level.random.nextFloat() * 0.2F);
        level.gameEvent(ctx.getPlayer(), GameEvent.BLOCK_CHANGE, pos);
    }

    /** A few flecks of the paint going on (or coming off) where the brush touched. */
    private static void splash(Level level, Vec3 at, Direction face, Paint paint) {
        int rgb = paint.rgb();
        DustParticleOptions fleck = new DustParticleOptions(new Vector3f(((rgb >> 16) & 255) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F), 0.7F);
        for (int i = 0; i < 6; i++) {
            double x = at.x + face.getStepX() * 0.05 + (level.random.nextDouble() - 0.5) * 0.4;
            double y = at.y + face.getStepY() * 0.05 + (level.random.nextDouble() - 0.5) * 0.4;
            double z = at.z + face.getStepZ() * 0.05 + (level.random.nextDouble() - 0.5) * 0.4;
            level.addParticle(fleck, x, y, z, 0, 0, 0);
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        DyeColor dye = colour(stack);
        return dye == null ? super.getName(stack)
                : Component.translatable(getDescriptionId() + ".dyed", Component.translatable("color.minecraft." + dye.getSerializedName()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + (colour(stack) == null ? ".clean" : ".loaded")).withStyle(ChatFormatting.GRAY));
    }
}
