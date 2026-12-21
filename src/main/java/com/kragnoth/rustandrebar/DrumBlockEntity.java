package com.kragnoth.rustandrebar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** One oil drum's 8 buckets. It keeps them when broken (they go into the dropped item) and gets them back when placed. */
public class DrumBlockEntity extends BlockEntity {
    public static final int CAPACITY = 8000;

    private final DrumTank tank = new DrumTank(CAPACITY, this::changed);

    public DrumBlockEntity(BlockPos pos, BlockState state) {
        super(RustAndRebar.DRUM_BE.get(), pos, state);
    }

    public DrumTank tank() {
        return tank;
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        SimpleFluidContent content = input.get(RustAndRebar.FLUID.get());
        if (content != null) {
            tank.load(content.copy());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!tank.isEmpty()) {
            components.set(RustAndRebar.FLUID.get(), SimpleFluidContent.copyOf(tank.getFluid()));
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("Fluid");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!tank.isEmpty()) {
            output.store("Fluid", FluidStack.CODEC, tank.getFluid());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        tank.load(input.read("Fluid", FluidStack.CODEC).orElse(FluidStack.EMPTY));
    }

    /** What clients were last told, and the comparator level last signalled: see {@link #changed()}. */
    private FluidStack synced = FluidStack.EMPTY;
    private int lastSignal = -1;

    /**
     * After the fluid changes: tell comparators only when the 0-15 level moves (a pipe filling a large tower
     * changes it every tick, and every block of the tank has neighbours), and send the contents to clients
     * (Jade, client-side fluid lookups) when the fluid kind changes, the tank empties or fills, or it has moved
     * a bucket since the last time, not every tick.
     */
    private void changed() {
        setChanged();
        if (level == null || level.isClientSide()) {
            return;
        }
        int signal = TankBlock.signal(tank);
        if (signal != lastSignal) {
            lastSignal = signal;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        FluidStack now = tank.getFluid();
        boolean worthSending = !FluidStack.isSameFluidSameComponents(now, synced) || now.isEmpty() != synced.isEmpty()
                || now.getAmount() == tank.getCapacity() || Math.abs(now.getAmount() - synced.getAmount()) >= 1000;
        if (worthSending) {
            synced = now.copy();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
