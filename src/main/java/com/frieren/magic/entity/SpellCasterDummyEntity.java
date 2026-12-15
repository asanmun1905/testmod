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

    private static final EntityDataAccessor<Long> HOLES =
            SynchedEntityData.defineId(SpellCasterDummyEntity.class, EntityDataSerializers.LONG);
    public long holes() { return entityData.get(HOLES); }
    public void setHoles(long mask) { entityData.set(HOLES, mask); }

    private static final float MAX_BARRIER_MANA = 4500.0f;
    private float barrierMana = MAX_BARRIER_MANA;
    private int ticksSinceLastBarrierHit = 100;

    public SpellCasterDummyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HOLES, 0L);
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
        if (type == ModEntities.DEFENSIVE_BARRIER_CASTER.get() || hasPermanentBarrier()) return "defensive_barrier";
        return "zoltraak_single";
    }

    // The entity type survives saving, reloading and tracking without a custom flag.
    public boolean hasPermanentBarrier() {
        return getType() == ModEntities.PERMANENT_BARRIER_CASTER.get();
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
        if (hasPermanentBarrier()) return true;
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
        if (hasPermanentBarrier()) return;
        if ("defensive_barrier".equals(getSpellId())) {
            if (entityData.get(DATA_BARRIER_BROKEN_TICKS) <= 0)
                com.frieren.magic.spell.DefensiveBarrierSpell.notifyShatter(this);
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
        if (hasPermanentBarrier() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !(source.getDirectEntity() instanceof net.minecraft.world.entity.player.Player player && player.isCreative())) {
            return false;
        }
        if (MagicPractice.isTarget(this)) amount = Math.min(amount, Math.max(0, getHealth() - 1));
        return super.hurt(source, amount);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        Float yaw = com.frieren.magic.item.CasterEgg.placementYaw();
        if (yaw != null) {
            setYRot(yaw);
            setYHeadRot(yaw);
            yRotO = yHeadRotO = yBodyRot = yBodyRotO = yaw;
        }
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
                if (ticksSinceLastBarrierHit == 100 || entityData.get(DATA_BARRIER_BROKEN_TICKS) == 1) {
                    com.frieren.magic.spell.DefensiveBarrierSpell.resetCells(this);
                }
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

                }
            } else if ("zoltraak_rapid".equals(spellId) && this.tickCount % 3 == 0) {
                fireRapidShot(serverLevel);
            } else if (tickCount % 2 == 0 && ("zoltraak_single".equals(spellId) || "zoltraak_large".equals(spellId)
                    || "vollzanbel".equals(spellId))) {
                testShield(serverLevel, spellId);
            }
        }
    }

    // Demonstrators stress the actual facet without dealing beam damage to bystanders.
    private void testShield(ServerLevel level, String spell) {
        boolean large = spell.equals("zoltraak_large"), fire = spell.equals("vollzanbel");
        Vec3 eye = getEyePosition(), look = getLookAngle().normalize();
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 start = large ? eye.add(look.scale(2.5)) : eye.add(look.scale(fire ? 1.65 : 1.45))
                .add(right.scale((getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1) * (fire ? .34 : .28)))
                .add(0, -.14, 0);
        double range = large ? ModConfig.ZOLTRAAK_LARGE_RANGE.get()
                : fire ? ModConfig.VOLLZANBEL_RANGE.get() : ModConfig.ZOLTRAAK_SINGLE_RANGE.get();
        double focus = fire ? ModConfig.VOLLZANBEL_FOCUS_RADIUS.get() : 0;
        double slope = fire ? Math.tan(Math.toRadians(ModConfig.VOLLZANBEL_CONE_HALF_ANGLE.get())) : 0;
        var hit = fire ? com.frieren.magic.spell.BarrierPlane.firstCone(level, this, start,
                com.frieren.magic.spell.ZoltraakSpell.trace(this, start, look, range).getLocation(), 1, focus, slope)
                : com.frieren.magic.spell.ZoltraakSpell.beamPath(this, eye, start, look, range, 1, large).shield();
        if (hit == null) return;
        if (hit.axisPoint().subtract(start).dot(look) <= 0) {
            com.frieren.magic.spell.DefensiveBarrierSpell.absorb(level, hit, spell, large ? 1.9f : 1.2f);
            return;
        }
        double distance = start.distanceTo(hit.axisPoint());
        double front = large ? com.frieren.magic.spell.BeamTiming.length(distance, tickCount / 20d, 0,
                ModConfig.ZOLTRAAK_LARGE_EXPAND_SPEED.get()) : com.frieren.magic.spell.BeamTiming.front(distance,
                tickCount, fire ? com.frieren.magic.spell.BeamTiming.FIRE : com.frieren.magic.spell.BeamTiming.SINGLE);
        if (front < distance) return;
        if (fire) com.frieren.magic.spell.DefensiveBarrierSpell.absorbWide(level, hit, spell, 1.2f, focus + distance * slope);
        else com.frieren.magic.spell.DefensiveBarrierSpell.absorb(level, hit, spell, large ? 1.9f : 1.2f);
    }

    private void fireRapidShot(ServerLevel serverLevel) {
        int circleCount = Math.max(3, ModConfig.ZOLTRAAK_RAPID_CIRCLE_COUNT.get());
        int slot = (this.tickCount / 3) % circleCount;

        Vec3 look = getLookAngle().normalize();
        Vec3 muzzle = com.frieren.magic.spell.ZoltraakSpell.rapidOrigin(this, look, slot, circleCount);
        if (muzzle == null) return;

        ZoltraakProjectileEntity proj = new ZoltraakProjectileEntity(serverLevel, this, 0.0f, false);
        proj.setRapid(true);
        proj.setPos(muzzle.x, muzzle.y, muzzle.z);
        proj.shoot(look.x, look.y, look.z, 2.4f, 0.01f);
        serverLevel.addFreshEntity(proj);

        ModNetworking.sendSpellVfx(serverLevel, "zoltraak_rapid_circle", muzzle, muzzle.add(look), slot == 0 ? 0.46f : 0.32f, 14);
    }
}
