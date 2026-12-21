package com.kragnoth.rustandrebar.compat.slagworks;

import com.kragnoth.slagworks.content.decoration.encasing.EncasedBlock;
import com.kragnoth.slagworks.content.decoration.encasing.EncasingRegistry;
import com.kragnoth.slagworks.content.fluids.FluidTransportBehaviour;
import com.kragnoth.slagworks.content.fluids.pipes.EncasedPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.FluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.GlassFluidPipeBlock;
import com.kragnoth.slagworks.content.fluids.pipes.StraightPipeBlockEntity;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The rusted sight-glass pipe: a straight rusted pipe with a worn, grimy glass window you can watch the fluid
 * through (Slagworks draws the fluid). Made by wrenching a straight rusted pipe; wrench it again to turn it back.
 */
public class RustedGlassPipeBlock extends GlassFluidPipeBlock {
    public RustedGlassPipeBlock(Properties properties) {
        super(properties);
    }

    /** Back to a rusted pipe (Slagworks's would make a copper one). */
    @Override
    public BlockState toRegularPipe(BlockGetter world, BlockPos pos, BlockState state) {
        Direction side = Direction.get(Direction.AxisDirection.POSITIVE, state.getValue(AXIS));
        Map<Direction, BooleanProperty> props = FluidPipeBlock.PROPERTY_BY_DIRECTION;
        FluidPipeBlock pipe = SlagworksCompat.PIPE.get();
        return pipe.updateBlockState(pipe.defaultBlockState().setValue(props.get(side), true).setValue(props.get(side.getOpposite()), true),
                side, null, world, pos);
    }

    /** Encased like the rusted pipe: weathered concrete or rusted casing (Slagworks's copper casing doesn't fit). */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        for (Block variant : EncasingRegistry.getVariants(SlagworksCompat.PIPE.get())) {
            if (!(variant instanceof EncasedBlock encased) || encased.getCasing().asItem() != stack.getItem()) {
                continue;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            BlockState out = variant.defaultBlockState();
            for (Direction d : Direction.values()) {
                out = out.setValue(EncasedPipeBlock.FACING_TO_PROPERTY_MAP.get(d), d.getAxis() == state.getValue(AXIS));
            }
            FluidTransportBehaviour.cacheFlows(level, pos);
            level.setBlockAndUpdate(pos, out);
            FluidTransportBehaviour.loadFlows(level, pos);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        return new ItemStack(SlagworksCompat.PIPE.get());
    }

    @Override
    public BlockEntityType<? extends StraightPipeBlockEntity> getBlockEntityType() {
        return SlagworksCompat.GLASS_PIPE_BE.get();
    }
}
