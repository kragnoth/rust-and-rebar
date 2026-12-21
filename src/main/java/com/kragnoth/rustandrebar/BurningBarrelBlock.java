package com.kragnoth.rustandrebar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/**
 * A burn barrel: an oil drum with its lid cut out and holes punched round the bottom, a fire going inside. Lit, it
 * gives full light, crackles, throws up smoke and sparks, and burns whatever stands on it (unless sneaking, as on
 * magma). Flint and steel, a fire charge or a burning arrow light it; a shovel puts it out, as with a campfire.
 */
public class BurningBarrelBlock extends Block {
    public static final MapCodec<BurningBarrelBlock> CODEC = simpleCodec(BurningBarrelBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 2, 13, 16, 14), Block.box(2, 0, 3, 14, 16, 13));

    public BurningBarrelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    /** Lit by anything that lights a campfire, put out by anything that douses one. */
    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (ability == ItemAbilities.FIRESTARTER_LIGHT && !state.getValue(LIT)) {
            return state.setValue(LIT, true);
        }
        if (ability == ItemAbilities.SHOVEL_DOUSE && state.getValue(LIT)) {
            if (!simulate) {
                douse(context.getPlayer(), context.getLevel(), context.getClickedPos());
            }
            return state.setValue(LIT, false);
        }
        return super.getToolModifiedState(state, context, ability, simulate);
    }

    private static void douse(@Nullable Entity entity, Level level, BlockPos pos) {
        if (level.isClientSide()) {
            RandomSource r = level.getRandom();
            for (int i = 0; i < 12; i++) {
                level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 1.0,
                        pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.06, 0);
            }
        } else {
            level.playSound(null, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        level.gameEvent(entity, GameEvent.BLOCK_CHANGE, pos);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        BlockPos pos = hit.getBlockPos();
        if (level instanceof ServerLevel server && projectile.isOnFire() && projectile.mayInteract(server, pos) && !state.getValue(LIT)) {
            level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL_IMMEDIATE);
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(LIT) && !entity.isSteppingCarefully() && entity instanceof LivingEntity) {
            entity.hurt(level.damageSources().campfire(), 1.0F);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        if (random.nextInt(8) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F + random.nextFloat(), random.nextFloat() * 0.7F + 0.6F, false);
        }
        if (random.nextInt(24) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6F + random.nextFloat() * 0.4F, random.nextFloat() * 0.5F + 0.6F, false);
        }
        // a lazy column of smoke, now and then a tall one like a campfire's, sparks and the odd lick of flame
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.5, y + 0.2, z + (random.nextDouble() - 0.5) * 0.5, 0, 0.04, 0);
        }
        if (random.nextInt(5) == 0) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, x + (random.nextDouble() - 0.5) * 0.4, y + 0.3, z + (random.nextDouble() - 0.5) * 0.4, 0, 0.03, 0);
        }
        if (random.nextInt(14) == 0) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x + (random.nextDouble() - 0.5) * 0.3, y + 0.3,
                    z + (random.nextDouble() - 0.5) * 0.3, 0, 0.07, 0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.FLAME, x + (random.nextDouble() - 0.5) * 0.4, y + 0.05, z + (random.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
        }
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, y, z, random.nextFloat() / 2.0F, 5.0E-5, random.nextFloat() / 2.0F);
        }
    }
}
