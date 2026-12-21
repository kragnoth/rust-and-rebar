package com.kragnoth.rustandrebar;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/** One fluid, up to a capacity: what a drum or a raised tank holds, and what pipes and buckets reach it through. */
public class DrumTank extends FluidStacksResourceHandler {
    private final Runnable changed;

    /** @param changed run whenever the contents change, except when they're {@link #load loaded} */
    public DrumTank(int capacity, Runnable changed) {
        super(1, capacity);
        this.changed = changed;
    }

    public FluidStack getFluid() {
        return stacks.get(0);
    }

    public boolean isEmpty() {
        return getFluid().isEmpty();
    }

    public int getFluidAmount() {
        return getFluid().getAmount();
    }

    public int getCapacity() {
        return capacity;
    }

    /** Puts {@code fluid} in, in place of whatever was there. */
    public void setFluid(FluidStack fluid) {
        set(0, FluidResource.of(fluid), fluid.getAmount());
    }

    /** The same, from saved data: nobody is told. */
    void load(FluidStack fluid) {
        stacks.set(0, fluid.copy());
    }

    @Override
    protected void onContentsChanged(int index, FluidStack previous) {
        changed.run();
    }
}
