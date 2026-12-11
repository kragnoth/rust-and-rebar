package com.kragnoth.rustandrebar.compat.create;

import com.simibubi.create.content.decoration.encasing.EncasedBlock;
import com.simibubi.create.content.decoration.encasing.EncasingRegistry;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.GlassFluidPipeBlock;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * The rusted sight-glass pipe: a straight rusted pipe with a worn, grimy glass window you can watch the fluid
 * through (Create draws the fluid). Made by wrenching a straight rusted pipe; wrench it again to turn it back.
 */
public class RustedGlassPipeBlock extends GlassFluidPipeBlock {
    public RustedGlassPipeBlock(Properties properties) {
        super(properties);
    }

    /** Back to a rusted pipe (Create's would make a copper one). */
    @Override
    public BlockState toRegularPipe(LevelAccessor world, BlockPos pos, BlockState state) {
        Direction side = Direction.get(Direction.AxisDirection.POSITIVE, state.getValue(AXIS));
        Map<Direction, BooleanProperty> props = FluidPipeBlock.PROPERTY_BY_DIRECTION;
        FluidPipeBlock pipe = CreateCompat.PIPE.get();
        return pipe.updateBlockState(pipe.defaultBlockState().setValue(props.get(side), true).setValue(props.get(side.getOpposite()), true),
                side, null, world, pos);
    }

    /** Encased like the rusted pipe: weathered concrete or rusted casing (Create's copper casing doesn't fit). */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        for (Block variant : EncasingRegistry.getVariants(CreateCompat.PIPE.get())) {
            if (!(variant instanceof EncasedBlock encased) || encased.getCasing().asItem() != stack.getItem()) {
                continue;
            }
            if (level.isClientSide) {
                return ItemInteractionResult.SUCCESS;
            }
            BlockState out = variant.defaultBlockState();
            for (Direction d : Direction.values()) {
                out = out.setValue(EncasedPipeBlock.FACING_TO_PROPERTY_MAP.get(d), d.getAxis() == state.getValue(AXIS));
            }
            FluidTransportBehaviour.cacheFlows(level, pos);
            level.setBlockAndUpdate(pos, out);
            FluidTransportBehaviour.loadFlows(level, pos);
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(CreateCompat.PIPE.get());
    }
}
