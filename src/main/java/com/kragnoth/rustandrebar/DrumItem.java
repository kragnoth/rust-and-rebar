package com.kragnoth.rustandrebar;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

/**
 * The oil drum as an item: a portable 8-bucket tank, like Mekanism's. Sneak-right-click the air to switch between
 * Place mode (it places as a block, keeping its fluid) and Bucket mode (it scoops up and pours out fluid a bucket
 * at a time). Either way other mods' tanks and machines can fill and empty it.
 */
public class DrumItem extends BlockItem {
    public DrumItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    public static boolean bucketMode(ItemStack stack) {
        return stack.getOrDefault(RustAndRebar.BUCKET_MODE.get(), false);
    }

    public static FluidStack contents(ItemStack stack) {
        return stack.getOrDefault(RustAndRebar.FLUID.get(), SimpleFluidContent.EMPTY).copy();
    }

    private static void setContents(ItemStack stack, FluidStack fluid) {
        if (fluid.isEmpty()) {
            stack.remove(RustAndRebar.FLUID.get());
        } else {
            stack.set(RustAndRebar.FLUID.get(), SimpleFluidContent.copyOf(fluid));
        }
    }

    /** "3.5" for 3500 mB. */
    public static String buckets(int mb) {
        return mb % 1000 == 0 ? Integer.toString(mb / 1000) : String.format("%.1f", mb / 1000.0);
    }

    /** Fluid handler for one drum item. A stack of several won't fill or drain (that would copy the fluid to all). */
    public static class Handler extends FluidHandlerItemStack {
        public Handler(ItemStack stack) {
            super(RustAndRebar.FLUID, stack, DrumBlockEntity.CAPACITY);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return container.getCount() == 1 ? super.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return container.getCount() == 1 ? super.drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return container.getCount() == 1 ? super.drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (bucketMode(ctx.getItemInHand())) {
            return InteractionResult.PASS; // handled by use(), like a bucket
        }
        return super.useOn(ctx);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            boolean bucket = !bucketMode(stack);
            stack.set(RustAndRebar.BUCKET_MODE.get(), bucket);
            player.displayClientMessage(Component.translatable(bucket ? "message.rustandrebar.drum.bucket_mode" : "message.rustandrebar.drum.place_mode"), true);
            level.playSound(player, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.5F, bucket ? 1.3F : 0.9F);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (!bucketMode(stack)) {
            return InteractionResultHolder.pass(stack);
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(stack);
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos.relative(hit.getDirection()), hit.getDirection(), stack)) {
            return InteractionResultHolder.fail(stack);
        }
        // work on a single drum, even from a stack
        ItemStack drum = stack.getCount() > 1 ? stack.copyWithCount(1) : stack;
        FluidStack held = contents(drum);
        BlockState state = level.getBlockState(pos);
        FluidState fluid = level.getFluidState(pos);
        boolean done = false;
        if (fluid.isSource() && state.getBlock() instanceof BucketPickup pickup) {
            FluidStack scoop = new FluidStack(fluid.getType(), 1000);
            if ((held.isEmpty() || FluidStack.isSameFluidSameComponents(held, scoop)) && held.getAmount() + 1000 <= DrumBlockEntity.CAPACITY) {
                if (!level.isClientSide) {
                    ItemStack bucket = pickup.pickupBlock(player, level, pos, state);
                    if (!bucket.isEmpty()) {
                        setContents(drum, held.isEmpty() ? scoop : held.copyWithAmount(held.getAmount() + 1000));
                        pickup.getPickupSound(state).ifPresent(s -> player.playNotifySound(s, SoundSource.PLAYERS, 1.0F, 1.0F));
                    }
                }
                done = true;
            }
        }
        if (!done && held.getAmount() >= 1000) {
            BlockPos target = state.getBlock() instanceof LiquidBlockContainer c && c.canPlaceLiquid(player, level, pos, state, held.getFluid())
                    ? pos : pos.relative(hit.getDirection());
            if (!level.isClientSide) {
                FluidUtil.tryPlaceFluid(player, level, hand, target, new Handler(drum), held.copyWithAmount(1000));
            }
            done = true;
        }
        if (!done) {
            return InteractionResultHolder.pass(stack);
        }
        if (drum != stack && !level.isClientSide) {
            stack.shrink(1);
            if (!player.getInventory().add(drum)) {
                player.drop(drum, false);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !contents(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * contents(stack).getAmount() / DrumBlockEntity.CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x6E8FB0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FluidStack f = contents(stack);
        tooltip.add(f.isEmpty() ? Component.translatable("tooltip.rustandrebar.drum.empty").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.rustandrebar.drum.holds", buckets(f.getAmount()), buckets(DrumBlockEntity.CAPACITY), f.getHoverName())
                        .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(bucketMode(stack) ? "tooltip.rustandrebar.drum.bucket_mode" : "tooltip.rustandrebar.drum.place_mode")
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("tooltip.rustandrebar.drum.toggle").withStyle(ChatFormatting.DARK_GRAY));
    }
}
