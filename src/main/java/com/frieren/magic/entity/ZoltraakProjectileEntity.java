package com.frieren.magic.entity;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class ZoltraakProjectileEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> DATA_RAPID =
            SynchedEntityData.defineId(ZoltraakProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    private float damage = 12.0f;
    private boolean isPiercing = false;
    public final List<Vec3> clientTrail = new ArrayList<>();

    public ZoltraakProjectileEntity(EntityType<? extends ThrowableItemProjectile> entityType, Level level) {
        super(entityType, level);
        this.setNoGravity(true); // Zoltraak viaja en línea recta perfecta
    }

    public ZoltraakProjectileEntity(Level level, LivingEntity shooter, float damage, boolean piercing) {
        super(ModEntities.ZOLTRAAK_PROJECTILE.get(), shooter, level);
        this.damage = damage;
        this.isPiercing = piercing;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_RAPID, false);
    }

    public void setRapid(boolean rapid) {
        this.entityData.set(DATA_RAPID, rapid);
    }

    public boolean isRapid() {
        return this.entityData.get(DATA_RAPID);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.SNOWBALL;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            clientTrail.add(this.position());
            int maxPts = isRapid() ? 9 : 6;
            while (clientTrail.size() > maxPts) {
                clientTrail.remove(0);
            }
            return;
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            if (!isRapid()) {
                serverLevel.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 1, 0.02, 0.02, 0.02, 0.01);
            }
        }

        // Si viaja demasiado lejos sin impactar (desvanecimiento tras 100 ticks = 5 segundos)
        if (this.tickCount > 100) {
            this.discard();
        }
    }

    private void steerTowardNearestEnemy(ServerLevel level) {
        Vec3 pos = this.position();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        if (speed < 0.05) return;
        Vec3 fwd = vel.normalize();

        double searchRadius = 22.0;
        AABB box = new AABB(pos.x - searchRadius, pos.y - searchRadius, pos.z - searchRadius,
                pos.x + searchRadius, pos.y + searchRadius, pos.z + searchRadius);
        var owner = this.getOwner();
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != owner && !e.isSpectator());

        LivingEntity best = null;
        double bestDistSq = searchRadius * searchRadius;
        for (LivingEntity cand : candidates) {
            Vec3 toCand = cand.getBoundingBox().getCenter().subtract(pos);
            double dSq = toCand.lengthSqr();
            if (dSq > 0.25 && dSq < bestDistSq && toCand.normalize().dot(fwd) > 0.65) {
                bestDistSq = dSq;
                best = cand;
            }
        }
        if (best != null) {
            Vec3 desiredDir = best.getBoundingBox().getCenter().subtract(pos).normalize();
            Vec3 newDir = fwd.lerp(desiredDir, 0.28).normalize();
            this.setDeltaMovement(newDir.scale(speed));
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (result.getEntity() instanceof LivingEntity target && !this.level().isClientSide) {
            // Zoltraak es magia perforante mata-demonios: ignora defensas estándar
            MagicPractice.hit(getOwner(), target, this.damageSources().magic(), this.damage);
            target.invulnerableTime = 0; // Permite daño rápido

            if (this.level() instanceof ServerLevel serverLevel) {
                Vec3 hitPos = this.position();
                if (isRapid()) {
                    ModNetworking.sendSpellVfx(serverLevel, "zoltraak_rapid_impact", hitPos, hitPos, 0.75f, 7);
                } else {
                    serverLevel.sendParticles(ParticleTypes.EXPLOSION, hitPos.x, hitPos.y, hitPos.z, 1, 0, 0, 0, 0);
                }
            }

            if (!this.isPiercing) {
                this.discard();
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel serverLevel) {
            Vec3 hitPos = result.getLocation();
            if (isRapid()) {
                ModNetworking.sendSpellVfx(serverLevel, "zoltraak_rapid_impact", hitPos, hitPos, 0.75f, 7);
            } else {
                serverLevel.sendParticles(ParticleTypes.END_ROD, hitPos.x, hitPos.y, hitPos.z, 6, 0.2, 0.2, 0.2, 0.04);
            }
        }
        this.discard();
    }
}
