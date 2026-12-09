package com.frieren.magic.entity;

import com.frieren.magic.ModConfig;
import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModEntities;
import com.frieren.magic.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Mob estacionario de demostración que lanza continuamente una variante de Zoltraak, Vollzanbel
 * o mantiene la Barrera Defensiva hexagonal para poder inspeccionar y probar hechizos.
 */
public class SpellCasterDummyEntity extends PathfinderMob {

    private static final EntityDataAccessor<Integer> DATA_BARRIER_BROKEN_TICKS =
            SynchedEntityData.defineId(SpellCasterDummyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_BARRIER_INTEGRITY =
            SynchedEntityData.defineId(SpellCasterDummyEntity.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Boolean> DATA_PRACTICE_TARGET =
            SynchedEntityData.defineId(SpellCasterDummyEntity.class, EntityDataSerializers.BOOLEAN);

    private static final float MAX_BARRIER_MANA = 4500.0f;
    private float barrierMana = MAX_BARRIER_MANA;
    private int ticksSinceLastBarrierHit = 100;

    public SpellCasterDummyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BARRIER_BROKEN_TICKS, 0);
        builder.define(DATA_BARRIER_INTEGRITY, 1.0f);
        builder.define(DATA_PRACTICE_TARGET, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 500.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    public String getSpellId() {
        if (this.entityData.get(DATA_PRACTICE_TARGET)) return "practice_target";
        EntityType<?> type = this.getType();
        if (type == ModEntities.ZOLTRAAK_RAPID_CASTER.get()) return "zoltraak_rapid";
        if (type == ModEntities.ZOLTRAAK_LARGE_CASTER.get()) return "zoltraak_large";
        if (type == ModEntities.VOLLZANBEL_CASTER.get()) return "vollzanbel";
        if (type == ModEntities.DEFENSIVE_BARRIER_CASTER.get()) return "defensive_barrier";
        return "zoltraak_single";
    }

    public boolean isDefensiveBarrierActive() {
        return this.isAlive()
                && "defensive_barrier".equals(getSpellId())
                && this.entityData.get(DATA_BARRIER_BROKEN_TICKS) <= 0;
    }

    public float getBarrierIntegrity() {
        return Math.max(0.0f, Math.min(1.0f, this.entityData.get(DATA_BARRIER_INTEGRITY)));
    }

    /**
     * Consume maná de la barrera del dummy al bloquear hechizos/proyectiles.
     * Devuelve false si se agota y la barrera se quiebra.
     */
    public boolean consumeBarrierMana(float amount) {
        if (!"defensive_barrier".equals(getSpellId())) return false;
        this.ticksSinceLastBarrierHit = 0;
        this.barrierMana = Math.max(0.0f, this.barrierMana - amount);
        this.entityData.set(DATA_BARRIER_INTEGRITY, this.barrierMana / MAX_BARRIER_MANA);
        if (this.barrierMana <= 0.01f) {
            shatterBarrierFor(80);
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.5f, 0.8f);
                sl.playSound(null, this.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5f, 0.8f);
            }
            return false;
        }
        return true;
    }

    public void shatterBarrierFor(int ticks) {
        if ("defensive_barrier".equals(getSpellId())) {
            this.entityData.set(DATA_BARRIER_BROKEN_TICKS, Math.max(ticks, 20));
            this.barrierMana = 0.0f;
            this.entityData.set(DATA_BARRIER_INTEGRITY, 0.0f);
        }
    }

    @Override
    protected void registerGoals() {
        // Sin IA de movimiento: permanece quieto mirando en la dirección en que fue invocado
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (MagicPractice.isTarget(this)) amount = Math.min(amount, Math.max(0, getHealth() - 1));
        return super.hurt(source, amount);
    }

    @Override
    public void tick() {
        boolean practice = MagicPractice.isTarget(this);
        if (practice) this.setDeltaMovement(Vec3.ZERO);
        super.tick();
        this.setXRot(0.0f);
        this.xRotO = 0.0f;
        this.yBodyRot = this.getYRot();
        this.yBodyRotO = this.yBodyRot;
        this.yHeadRot = this.getYRot();
        this.yHeadRotO = this.yHeadRot;
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            this.entityData.set(DATA_PRACTICE_TARGET, practice);
            if (practice) {
                this.setHealth(this.getMaxHealth());
                this.setRemainingFireTicks(0);
                return;
            }
            if (this.getMainHandItem().isEmpty()) {
                this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.ELVEN_STAFF.get()));
            }
            String spellId = getSpellId();
            if (!"defensive_barrier".equals(spellId) && !this.isUsingItem()) {
                this.startUsingItem(InteractionHand.MAIN_HAND);
            }

            if ("defensive_barrier".equals(spellId)) {
                this.ticksSinceLastBarrierHit++;
                int broken = this.entityData.get(DATA_BARRIER_BROKEN_TICKS);
                if (broken > 0) {
                    int next = broken - 1;
                    this.entityData.set(DATA_BARRIER_BROKEN_TICKS, next);
                    if (next == 0) {
                        this.barrierMana = MAX_BARRIER_MANA;
                        this.entityData.set(DATA_BARRIER_INTEGRITY, 1.0f);
                    }
                } else {
                    if (this.ticksSinceLastBarrierHit > 40 && this.barrierMana < MAX_BARRIER_MANA) {
                        this.barrierMana = Math.min(MAX_BARRIER_MANA, this.barrierMana + 1.5f);
                        this.entityData.set(DATA_BARRIER_INTEGRITY, this.barrierMana / MAX_BARRIER_MANA);
                    }
                    deflectIncomingProjectiles(serverLevel);
                }
            } else if ("zoltraak_rapid".equals(spellId) && this.tickCount % 3 == 0) {
                fireRapidShot(serverLevel);
            }
        }
    }

    private void deflectIncomingProjectiles(ServerLevel serverLevel) {
        Vec3 look = this.getLookAngle().normalize();
        Vec3 barrierCenter = this.getEyePosition().add(look.scale(1.65));
        AABB deflectBox = AABB.ofSize(barrierCenter, 4.4, 4.4, 4.4);
        for (Projectile p : serverLevel.getEntitiesOfClass(Projectile.class, deflectBox,
                proj -> proj.isAlive() && proj.getOwner() != this)) {
            Vec3 toProj = p.position().subtract(this.getEyePosition());
            if (look.dot(toProj.normalize()) < 0.15) continue;
            if (!consumeBarrierMana(1.2f)) break;
            Vec3 pushDir = toProj.normalize().add(0, 0.2, 0);
            double speed = Math.max(1.0, p.getDeltaMovement().length() * 1.2);
            p.setDeltaMovement(pushDir.scale(speed));
            p.hasImpulse = true;
            p.hurtMarked = true;
            if (p instanceof ZoltraakProjectileEntity zp) {
                com.frieren.magic.spell.DefensiveBarrierSpell.notifyBarrierSpellHit(
                        serverLevel, this, zp.isRapid() ? "zoltraak_rapid" : "zoltraak_single", pushDir);
            } else {
                com.frieren.magic.spell.DefensiveBarrierSpell.notifyBarrierSpellHit(
                        serverLevel, this, "zoltraak_rapid", pushDir);
            }
            serverLevel.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.2f, 1.4f);
        }
    }

    private void fireRapidShot(ServerLevel serverLevel) {
        int circleCount = Math.max(3, ModConfig.ZOLTRAAK_RAPID_CIRCLE_COUNT.get());
        int slot = (this.tickCount / 3) % circleCount;

        Vec3 eyePos = this.getEyePosition();
        Vec3 look = this.getLookAngle().normalize();
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();

        double frac = (slot + 0.5) / circleCount;
        double azimuth = (slot * 2.399963) + (this.tickCount * 0.05);
        double elevation = Math.toRadians(-10.0 + frac * 68.0);
        double domeRadius = 2.0 + (slot % 3) * 0.45;

        Vec3 radialHoriz = look.scale(Math.cos(azimuth)).add(right.scale(Math.sin(azimuth)));
        Vec3 sphereOffset = radialHoriz.scale(Math.cos(elevation) * domeRadius)
                .add(0.0, Math.sin(elevation) * domeRadius + 0.25, 0.0);
        Vec3 muzzle = eyePos.add(sphereOffset);

        ZoltraakProjectileEntity proj = new ZoltraakProjectileEntity(serverLevel, this, 0.0f, false);
        proj.setRapid(true);
        proj.setPos(muzzle.x, muzzle.y, muzzle.z);
        proj.shoot(look.x, look.y, look.z, 2.4f, 0.01f);
        serverLevel.addFreshEntity(proj);

        ModNetworking.sendSpellVfx(serverLevel, "zoltraak_rapid_circle", muzzle, muzzle.add(look), 0.25f, 14);
    }
}
