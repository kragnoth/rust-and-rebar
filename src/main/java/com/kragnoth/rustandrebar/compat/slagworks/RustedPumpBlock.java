package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.slagworks.content.fluids.pump.PumpBlock;
import com.kragnoth.slagworks.content.fluids.pump.PumpBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * A rusted Slagworks mechanical pump: a real Slagworks pump (driven by rotation, pushes fluid the way it faces, meshes
 * with cogs like Slagworks's), housed in rusted steel. Slagworks draws its spinning cog.
 */
public class RustedPumpBlock extends PumpBlock {
    public RustedPumpBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntityType<? extends PumpBlockEntity> getBlockEntityType() {
        return SlagworksCompat.PUMP_BE.get();
    }
}
