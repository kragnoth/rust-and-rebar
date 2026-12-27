package com.kragnoth.rustandrebar.compat.create;

import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * A rusted Create mechanical pump: a real Create pump (driven by rotation, pushes fluid the way it faces, meshes
 * with cogs like Create's), housed in rusted steel. Create draws its spinning cog.
 */
public class RustedPumpBlock extends PumpBlock {
    public RustedPumpBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends PumpBlockEntity> getBlockEntityType() {
        return CreateCompat.PUMP_BE.get();
    }
}
