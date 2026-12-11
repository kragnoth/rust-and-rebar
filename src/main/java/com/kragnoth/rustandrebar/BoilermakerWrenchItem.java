package com.kragnoth.rustandrebar;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * The Boilermaker's Wrench raises tanks. Main hand, sneak-right-click the ground with drums in the offhand for a
 * 2x2x2 ground tank (8 drums), with girders for a water tower (27 drums and 4 girders), or with lattice masts for
 * the large water tower (54 drums and 12 masts). The
 * drums come from anywhere in the inventory: empty ones first, then ones holding the same fluid, which is poured
 * into the new tank. It's tagged c:tools/wrench, so it also turns girders, beams and pipe arms.
 */
public class BoilermakerWrenchItem extends Item {
    public BoilermakerWrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isSecondaryUseActive() || ctx.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack off = player.getOffhandItem();
        TankKind kind = null;
        for (TankKind k : TankKind.values()) {
            if (off.is(k.frameItem())) {
                kind = k;
            }
        }
        Level level = ctx.getLevel();
        if (kind == null) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.rustandrebar.wrench.offhand").withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            Component problem = build(level, player, ctx.getClickedPos(), ctx.getClickedFace(), kind);
            if (problem != null) {
                player.displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Raise a tank, or say why not. */
    private static Component build(Level level, Player player, BlockPos clicked, Direction face, TankKind kind) {
        BlockPos base = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(face);
        // the ground tank runs ahead and to the right of where you clicked; the tower is centred on it
        Direction ahead = player.getDirection();
        Direction right = ahead.getClockWise();
        BlockPos origin;
        if (kind == TankKind.GROUND) {
            BlockPos far = base.relative(ahead).relative(right);
            origin = new BlockPos(Math.min(base.getX(), far.getX()), base.getY(), Math.min(base.getZ(), far.getZ()));
        } else {
            origin = base.offset(-kind.width / 2, 0, -kind.width / 2);
        }
        // room
        for (int y = 0; y < kind.height; y++) {
            for (int x = 0; x < kind.width; x++) {
                for (int z = 0; z < kind.width; z++) {
                    BlockPos p = origin.offset(x, y, z);
                    if (!level.isInWorldBounds(p) || !level.getBlockState(p).canBeReplaced() || !level.mayInteract(player, p)) {
                        return Component.translatable("message.rustandrebar.wrench.no_room");
                    }
                }
            }
        }
        AABB volume = new AABB(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + kind.width, origin.getY() + kind.height,
                origin.getZ() + kind.width);
        if (!level.getEntitiesOfClass(LivingEntity.class, volume).isEmpty()) {
            return Component.translatable("message.rustandrebar.wrench.stand_clear");
        }
        // materials: drums (empty first, then ones of one fluid) and girders
        FluidStack fluid = FluidStack.EMPTY;
        if (!player.getAbilities().instabuild) {
            Inventory inv = player.getInventory();
            List<int[]> takeDrums = new ArrayList<>(); // {slot, count}
            int have = 0;
            for (int i = 0; i < inv.getContainerSize() && have < kind.drums; i++) {
                ItemStack s = inv.getItem(i);
                if (s.is(RustAndRebar.RUSTED_DRUM_ITEM.get()) && DrumItem.contents(s).isEmpty()) {
                    int n = Math.min(s.getCount(), kind.drums - have);
                    takeDrums.add(new int[] {i, n});
                    have += n;
                }
            }
            for (int i = 0; i < inv.getContainerSize() && have < kind.drums; i++) {
                ItemStack s = inv.getItem(i);
                FluidStack f = s.is(RustAndRebar.RUSTED_DRUM_ITEM.get()) ? DrumItem.contents(s) : FluidStack.EMPTY;
                if (!f.isEmpty() && (fluid.isEmpty() || FluidStack.isSameFluidSameComponents(fluid, f))) {
                    int n = Math.min(s.getCount(), kind.drums - have);
                    takeDrums.add(new int[] {i, n});
                    have += n;
                    fluid = fluid.isEmpty() ? f.copyWithAmount(f.getAmount() * n) : fluid.copyWithAmount(fluid.getAmount() + f.getAmount() * n);
                }
            }
            int frames = 0;
            List<int[]> takeGirders = new ArrayList<>();
            for (int i = 0; i < inv.getContainerSize() && frames < kind.frames; i++) {
                ItemStack s = inv.getItem(i);
                if (s.is(kind.frameItem())) {
                    int n = Math.min(s.getCount(), kind.frames - frames);
                    takeGirders.add(new int[] {i, n});
                    frames += n;
                }
            }
            if (have < kind.drums || frames < kind.frames) {
                return switch (kind) {
                    case GROUND -> Component.translatable("message.rustandrebar.wrench.need_ground", kind.drums, have);
                    case TOWER -> Component.translatable("message.rustandrebar.wrench.need_tower", kind.drums, kind.frames, have, frames);
                    case LARGE_TOWER -> Component.translatable("message.rustandrebar.wrench.need_large_tower", kind.drums, kind.frames, have, frames);
                };
            }
            for (int[] t : takeDrums) {
                inv.getItem(t[0]).shrink(t[1]);
            }
            for (int[] t : takeGirders) {
                inv.getItem(t[0]).shrink(t[1]);
            }
            inv.setChanged();
        }
        // raise it
        for (int y = 0; y < kind.height; y++) {
            for (int x = 0; x < kind.width; x++) {
                for (int z = 0; z < kind.width; z++) {
                    BlockState part = RustAndRebar.TANK.get().defaultBlockState().setValue(TankBlock.KIND, kind)
                            .setValue(TankBlock.X, x).setValue(TankBlock.Y, y).setValue(TankBlock.Z, z);
                    level.setBlock(origin.offset(x, y, z), part, Block.UPDATE_ALL);
                }
            }
        }
        if (level.getBlockEntity(origin) instanceof TankBlockEntity be && !fluid.isEmpty()) {
            be.tank().setFluid(fluid);
        }
        level.playSound(null, origin, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6F, 0.8F);
        level.playSound(null, origin, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.rustandrebar.wrench.ground").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.rustandrebar.wrench.tower").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.rustandrebar.wrench.large_tower").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.rustandrebar.wrench.dismantle").withStyle(ChatFormatting.DARK_GRAY));
    }
}
