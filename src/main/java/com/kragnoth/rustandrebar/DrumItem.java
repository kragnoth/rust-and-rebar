package com.kragnoth.rustandrebar;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.fluid.ItemAccessFluidHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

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

    /** Whether using this on a drum or tank should move fluid: any fluid container but a drum in Place mode. */
    public static boolean movesFluid(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof DrumItem && !bucketMode(stack))
                && ItemAccess.forStack(stack).getCapability(Capabilities.Fluid.ITEM) != null;
    }

    /**
     * Fluid handler for a drum item. A stack of several won't fill or drain as one; whoever wants to can take a single
     * drum of it ({@link ItemAccess#oneByOne()}, as the bucket-style interactions do).
     */
    public static class Handler extends ItemAccessFluidHandler {
        public Handler(ItemAccess access) {
            super(access, RustAndRebar.FLUID.get(), DrumBlockEntity.CAPACITY);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return itemAccess.getAmount() == 1 ? super.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return itemAccess.getAmount() == 1 ? super.extract(index, resource, amount, transaction) : 0;
        }

        /** An emptied drum has no fluid component at all, so it stacks with ones that were never filled. */
        @Override
        protected ItemResource update(ItemResource drum, int index, FluidResource fluid, int amount) {
            return amount == 0 ? drum.without(component) : super.update(drum, index, fluid, amount);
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
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            boolean bucket = !bucketMode(stack);
            stack.set(RustAndRebar.BUCKET_MODE.get(), bucket);
            player.sendOverlayMessage(Component.translatable(bucket ? "message.rustandrebar.drum.bucket_mode" : "message.rustandrebar.drum.place_mode"));
            level.playSound(player, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.5F, bucket ? 1.3F : 0.9F);
            return InteractionResult.SUCCESS;
        }
        if (!bucketMode(stack)) {
            return InteractionResult.PASS;
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos.relative(hit.getDirection()), hit.getDirection(), stack)) {
            return InteractionResult.FAIL;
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
                if (!level.isClientSide()) {
                    ItemStack bucket = pickup.pickupBlock(player, level, pos, state);
                    if (!bucket.isEmpty()) {
                        setContents(drum, held.isEmpty() ? scoop : held.copyWithAmount(held.getAmount() + 1000));
                        pickup.getPickupSound(state).ifPresent(s -> level.playSound(null, player.blockPosition(), s, SoundSource.PLAYERS, 1.0F, 1.0F));
                    }
                }
                done = true;
            }
        }
        if (!done && held.getAmount() >= 1000) {
            BlockPos target = state.getBlock() instanceof LiquidBlockContainer c && c.canPlaceLiquid(player, level, pos, state, held.getFluid())
                    ? pos : pos.relative(hit.getDirection());
            if (!level.isClientSide()) {
                if (FluidUtil.tryPlaceFluid(FluidResource.of(held), player, level, target, false)) {
                    setContents(drum, held.copyWithAmount(held.getAmount() - 1000));
                }
            }
            done = true;
        }
        if (!done) {
            return InteractionResult.PASS;
        }
        if (drum != stack && !level.isClientSide()) {
            stack.shrink(1);
            if (!player.getInventory().add(drum)) {
                player.drop(drum, false);
            }
        }
        return InteractionResult.SUCCESS;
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
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        FluidStack f = contents(stack);
        tooltip.accept(f.isEmpty() ? Component.translatable("tooltip.rustandrebar.drum.empty").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.rustandrebar.drum.holds", buckets(f.getAmount()), buckets(DrumBlockEntity.CAPACITY), f.getHoverName())
                        .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(bucketMode(stack) ? "tooltip.rustandrebar.drum.bucket_mode" : "tooltip.rustandrebar.drum.place_mode")
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.accept(Component.translatable("tooltip.rustandrebar.drum.toggle").withStyle(ChatFormatting.DARK_GRAY));
    }
}
