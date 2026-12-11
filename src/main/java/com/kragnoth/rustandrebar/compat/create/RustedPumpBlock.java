package com.kragnoth.rustandrebar.compat.create;

import com.simibubi.create.content.fluids.pump.PumpBlock;

/**
 * A rusted Create mechanical pump: a real Create pump (driven by rotation, pushes fluid the way it faces, meshes
 * with cogs like Create's), housed in rusted steel. Create draws its spinning cog.
 */
public class RustedPumpBlock extends PumpBlock {
    public RustedPumpBlock(Properties properties) {
        super(properties);
    }
}
