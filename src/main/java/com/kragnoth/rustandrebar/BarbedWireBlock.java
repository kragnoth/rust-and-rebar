package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Coils of rusty barbed wire: anything pushing through is slowed right down, and scratched while it moves. */
public class BarbedWireBlock extends Block {
    public static final MapCodec<BarbedWireBlock> CODEC = simpleCodec(BarbedWireBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public BarbedWireBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BarbedWireBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects,
            boolean isPrecise) {
        entity.makeStuckInBlock(state, new Vec3(0.45, 0.6, 0.45));
        if (!level.isClientSide() && entity instanceof LivingEntity living) {
            double dx = Math.abs(entity.getX() - entity.xOld);
            double dz = Math.abs(entity.getZ() - entity.zOld);
            if (dx >= 0.003 || dz >= 0.003) {
                living.hurt(level.damageSources().cactus(), 1.0F);
            }
        }
    }
}
