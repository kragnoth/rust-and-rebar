package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.slagworks.content.fluids.pipes.EncasedPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlockEntity;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * A rusted pipe run through a block of its casing (weathered concrete or rusted casing), with a flanged pipe mouth
 * on every side the pipe leaves by. Right-click a rusted pipe with the casing to encase it; wrench it to break the
 * casing away again (the casing isn't given back, as with Slagworks's casings). All of that is Slagworks's encased pipe, which
 * finds the rusted pipe through the encasing registry.
 */
public class RustedEncasedPipeBlock extends EncasedPipeBlock {
    public RustedEncasedPipeBlock(Properties properties, Supplier<Block> casing) {
        super(properties, casing);
    }

    @Override
    public BlockEntityType<? extends FluidPipeBlockEntity> getBlockEntityType() {
        return SlagworksCompat.ENCASED_PIPE_BE.get();
    }
}
