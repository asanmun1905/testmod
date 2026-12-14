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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class ZoltraakProjectileEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> DATA_RAPID =
            SynchedEntityData.defineId(ZoltraakProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    private double distanceTravelled;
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
        Vec3 before = position();
        double range = isRapid() ? com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_RANGE.get()
                : com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_RANGE.get();
        if (!level().isClientSide) {
            double remaining = range - distanceTravelled;
            if (remaining <= 1e-6) {
                discard();
                return;
            }
            // Shorten the final step before Minecraft checks collisions.
            if (getDeltaMovement().lengthSqr() > remaining * remaining) {
                setDeltaMovement(getDeltaMovement().normalize().scale(remaining));
            }
        }
        if (level() instanceof ServerLevel server &&
                com.frieren.magic.spell.DefensiveBarrierSpell.interceptStep(server, this)) return;
        super.tick();
        if (isRemoved()) return;
        if (this.level().isClientSide) {
            clientTrail.add(this.position());
            int maxPts = isRapid() ? 9 : 6;
            while (clientTrail.size() > maxPts) {
                clientTrail.remove(0);
            }
            return;
        }

        distanceTravelled += before.distanceTo(position());
        if (distanceTravelled >= range - 1e-6) {
            discard();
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

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("Travelled", distanceTravelled);
        tag.putBoolean("Rapid", isRapid());
        tag.putFloat("SpellDamage", damage);
        tag.putBoolean("Piercing", isPiercing);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        distanceTravelled = Math.max(0, tag.getDouble("Travelled"));
        setRapid(tag.getBoolean("Rapid"));
        if (tag.contains("SpellDamage")) damage = tag.getFloat("SpellDamage");
        isPiercing = tag.getBoolean("Piercing");
    }

    private void showImpact(ServerLevel level, Vec3 point, Vec3 normal) {
        Vec3 surface = point.add(normal.scale(0.025));
        ModNetworking.sendSpellVfx(level, isRapid() ? "zoltraak_rapid_impact" : "zoltraak_single_impact",
                surface, surface.add(normal), isRapid() ? 0.75f : 1.15f, isRapid() ? 7 : 10);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (result.getEntity() instanceof LivingEntity target && !this.level().isClientSide) {
            // ThrowableProjectile can report the target's feet instead of the point of contact.
            Vec3 from = position();
            Vec3 to = from.add(getDeltaMovement());
            var bounds = target.getBoundingBox();
            Vec3 contact = bounds.clip(from, to).or(() -> bounds.inflate(0.3).clip(from, to)).orElse(from);
            // Zoltraak es magia perforante mata-demonios: ignora defensas estándar
            MagicPractice.hit(getOwner(), target, this.damageSources().magic(), this.damage);
            target.invulnerableTime = 0; // Permite daño rápido

            if (this.level() instanceof ServerLevel serverLevel) {
                showImpact(serverLevel, contact, getDeltaMovement().normalize().scale(-1));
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
            showImpact(serverLevel, result.getLocation(), Vec3.atLowerCornerOf(result.getDirection().getNormal()));
        }
        this.discard();
    }
}
