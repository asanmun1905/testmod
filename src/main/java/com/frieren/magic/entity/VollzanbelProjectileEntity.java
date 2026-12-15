package com.frieren.magic.entity;

import com.frieren.magic.spell.DefensiveBarrierSpell;
import com.frieren.magic.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public class VollzanbelProjectileEntity extends ThrowableItemProjectile {
    private float damage = 16.0f;

    public VollzanbelProjectileEntity(EntityType<? extends ThrowableItemProjectile> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true);
    }

    public VollzanbelProjectileEntity(Level level, LivingEntity shooter, float damage) {
        super(ModEntities.VOLLZANBEL_PROJECTILE.get(), shooter, level);
        this.damage = damage;
        this.setNoGravity(true);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.FIRE_CHARGE;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel serverLevel) {
            // VFX mejorado: Vollzanbel es una bola de fuego infernal naranja/rojo intenso
            // Núcleo ardiente
            serverLevel.sendParticles(ParticleTypes.FLAME,
                    this.getX(), this.getY(), this.getZ(),
                    8, 0.12, 0.12, 0.12, 0.05);
            // Lava salpicada
            serverLevel.sendParticles(ParticleTypes.LAVA,
                    this.getX(), this.getY(), this.getZ(),
                    3, 0.08, 0.08, 0.08, 0.02);
            // Humo negro denso de fuego infernal
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE,
                    this.getX(), this.getY(), this.getZ(),
                    4, 0.15, 0.15, 0.15, 0.01);
            // Estela de ascuas (cada 2 ticks)
            if (this.tickCount % 2 == 0) {
                serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        this.getX(), this.getY(), this.getZ(),
                        2, 0.05, 0.05, 0.05, 0.005);
            }
            // Destellos dorados del fuego infernal (cada 3 ticks)
            if (this.tickCount % 3 == 0) {
                serverLevel.sendParticles(ParticleTypes.GLOW,
                        this.getX(), this.getY(), this.getZ(),
                        2, 0.1, 0.1, 0.1, 0.01);
            }
        }

        if (this.tickCount > 100) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (result.getEntity() instanceof LivingEntity target && !this.level().isClientSide) {
            // Fuego infernal de Vollzanbel
            target.setRemainingFireTicks(200); // 10 segundos de fuego
            DefensiveBarrierSpell.tracedHit(getOwner(), target, this.damageSources().inFire(), this.damage);
            
            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(), 1, 0, 0, 0, 0);
            }
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel serverLevel) {
            BlockPos targetPos = result.getBlockPos().relative(result.getDirection());
            if (serverLevel.isEmptyBlock(targetPos)) {
                serverLevel.setBlockAndUpdate(targetPos, Blocks.FIRE.defaultBlockState());
            }
            serverLevel.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY(), this.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
        }
        this.discard();
    }
}
