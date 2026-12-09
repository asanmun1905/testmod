package com.frieren.magic.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class MimicEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_AWAKENED =
            SynchedEntityData.defineId(MimicEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BITING_TICKS =
            SynchedEntityData.defineId(MimicEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TRAPPED_PLAYER_ID =
            SynchedEntityData.defineId(MimicEntity.class, EntityDataSerializers.INT);

    private static final double AMBUSH_RANGE = 2.25D;
    private static final double SNEAK_AMBUSH_RANGE = 1.4D;
    private static final int TRAP_DURATION_TICKS = 80;
    private static final int TRAP_COOLDOWN_TICKS = 140;
    private static final int SLEEP_TIMEOUT_TICKS = 200;

    private int trapTicks = 0;
    private int trapCooldown = 0;
    private int idleSleepTimer = 0;

    // Interpolación suave en cliente para la animación de la tapa
    private float lidOpenProgress = 0.0F;
    private float prevLidOpenProgress = 0.0F;

    public MimicEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 45.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6D)
                .add(Attributes.ARMOR, 4.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_AWAKENED, false);
        builder.define(DATA_BITING_TICKS, 0);
        builder.define(DATA_TRAPPED_PLAYER_ID, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, false) {
            @Override
            public boolean canUse() {
                return MimicEntity.this.isAwakened() && !MimicEntity.this.isTrappingPlayer() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return MimicEntity.this.isAwakened() && !MimicEntity.this.isTrappingPlayer() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F) {
            @Override
            public boolean canUse() {
                return MimicEntity.this.isAwakened() && super.canUse();
            }
        });

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            @Override
            public boolean canUse() {
                return MimicEntity.this.isAwakened() && super.canUse();
            }
        });
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        // Alinear orientación como un cofre colocado en el mundo (múltiplos de 90°)
        float snappedYaw = Math.round(this.getYRot() / 90.0F) * 90.0F;
        this.setYRot(snappedYaw);
        this.setYBodyRot(snappedYaw);
        this.setYHeadRot(snappedYaw);
        this.yRotO = snappedYaw;
        this.yBodyRotO = snappedYaw;
        this.yHeadRotO = snappedYaw;
        return data;
    }

    public boolean isAwakened() {
        return this.entityData.get(DATA_AWAKENED);
    }

    public void setAwakened(boolean awakened) {
        this.entityData.set(DATA_AWAKENED, awakened);
    }

    public int getBitingTicks() {
        return this.entityData.get(DATA_BITING_TICKS);
    }

    public boolean isTrappingPlayer() {
        return this.entityData.get(DATA_TRAPPED_PLAYER_ID) != -1;
    }

    /**
     * Devuelve un valor entre 0.0 (cofre cerrado) y 1.0 (boca completamente abierta)
     * interpolado suavemente para el renderizado en cliente.
     */
    public float getLidOpenAmount(float partialTick) {
        return Mth.lerp(partialTick, this.prevLidOpenProgress, this.lidOpenProgress);
    }

    @Override
    public boolean isPushable() {
        return this.isAwakened();
    }

    @Override
    protected boolean isImmobile() {
        return !this.isAwakened() || super.isImmobile();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        updateLidAnimation();
    }

    private void updateLidAnimation() {
        this.prevLidOpenProgress = this.lidOpenProgress;

        float targetOpen;
        if (!this.isAwakened()) {
            targetOpen = 0.0F;
        } else if (this.getBitingTicks() > 0) {
            // Animación rápida de mordisco: abre grande y luego cierra de golpe
            int biting = this.getBitingTicks();
            targetOpen = biting > 5 ? 1.0F : 0.2F;
        } else if (this.isTrappingPlayer()) {
            // Mientras atrapa al jugador, mantiene la tapa semiabierta aplastándolo
            targetOpen = 0.45F + 0.1F * Mth.sin(this.tickCount * 0.4F);
        } else {
            // Acechando/persiguiendo con fauces abiertas y respiración amenazante
            targetOpen = 0.78F + 0.08F * Mth.sin(this.tickCount * 0.25F);
        }

        float speed = this.getBitingTicks() > 0 ? 0.45F : 0.18F;
        this.lidOpenProgress = Mth.lerp(speed, this.lidOpenProgress, targetOpen);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        if (this.trapCooldown > 0) {
            this.trapCooldown--;
        }

        int biting = this.getBitingTicks();
        if (biting > 0) {
            this.entityData.set(DATA_BITING_TICKS, biting - 1);
        }

        if (!this.isAwakened()) {
            checkAmbushProximity();
        } else {
            handleTrappedPlayer();
            handleSleepTimeout();
        }
    }

    private void checkAmbushProximity() {
        Player nearest = this.level().getNearestPlayer(this, AMBUSH_RANGE);
        if (nearest == null || nearest.isCreative() || nearest.isSpectator() || !nearest.isAlive()) {
            return;
        }

        double range = nearest.isCrouching() ? SNEAK_AMBUSH_RANGE : AMBUSH_RANGE;
        if (this.distanceToSqr(nearest) <= range * range && this.hasLineOfSight(nearest)) {
            awaken(nearest);
        }
    }

    private void handleTrappedPlayer() {
        int trappedId = this.entityData.get(DATA_TRAPPED_PLAYER_ID);
        if (trappedId == -1) {
            return;
        }

        Entity entity = this.level().getEntity(trappedId);
        if (!(entity instanceof ServerPlayer player)
                || !player.isAlive()
                || player.isCreative()
                || player.isSpectator()
                || this.distanceToSqr(player) > 36.0D
                || this.trapTicks <= 0) {
            releaseTrappedPlayer();
            return;
        }

        this.trapTicks--;
        this.idleSleepTimer = 0;

        // Mantener al jugador atrapado en la boca del Mímico
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.getYRot()).scale(0.5D);
        Vec3 mouthPos = this.position().add(forward.x, 0.15D, forward.z);
        if (player.distanceToSqr(mouthPos) > 0.2D) {
            Vec3 pull = mouthPos.subtract(player.position()).scale(0.45D);
            player.setDeltaMovement(pull.x, Math.max(-0.2D, pull.y), pull.z);
            player.hurtMarked = true;
        }

        // Mordiscos periódicos y sonidos terroríficos mientras está atrapado
        if (this.trapTicks % 20 == 0 && this.trapTicks > 0) {
            player.hurt(this.damageSources().mobAttack(this), 3.0F);
            this.entityData.set(DATA_BITING_TICKS, 8);
            this.level().playSound(null, this.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK,
                    SoundSource.HOSTILE, 0.9F, 0.85F);
            spawnTrapParticles();
        }

        if (this.trapTicks % 30 == 0) {
            this.level().playSound(null, this.blockPosition(), SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.HOSTILE, 0.8F, 1.0F);
        }
    }

    private void handleSleepTimeout() {
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive() || this.isTrappingPlayer()) {
            if (!this.isTrappingPlayer()) {
                this.idleSleepTimer++;
                if (this.idleSleepTimer >= SLEEP_TIMEOUT_TICKS) {
                    goBackToSleep();
                }
            }
        } else {
            this.idleSleepTimer = 0;
        }
    }

    public void awaken(@Nullable LivingEntity target) {
        if (!this.isAwakened()) {
            this.setAwakened(true);
            this.idleSleepTimer = 0;
            this.entityData.set(DATA_BITING_TICKS, 12);

            this.level().playSound(null, this.blockPosition(), SoundEvents.CHEST_OPEN,
                    SoundSource.HOSTILE, 1.0F, 0.65F);
            this.level().playSound(null, this.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK,
                    SoundSource.HOSTILE, 1.0F, 0.9F);

            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.SMOKE,
                        this.getX(), this.getY() + 0.6D, this.getZ(),
                        12, 0.35D, 0.25D, 0.35D, 0.04D);
            }
        }

        if (target != null && !(target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            this.setTarget(target);
        }
    }

    private void goBackToSleep() {
        releaseTrappedPlayer();
        this.setAwakened(false);
        this.setTarget(null);
        this.getNavigation().stop();
        this.idleSleepTimer = 0;

        float snappedYaw = Math.round(this.getYRot() / 90.0F) * 90.0F;
        this.setYRot(snappedYaw);
        this.setYBodyRot(snappedYaw);
        this.setYHeadRot(snappedYaw);

        this.level().playSound(null, this.blockPosition(), SoundEvents.CHEST_CLOSE,
                SoundSource.HOSTILE, 0.8F, 0.8F);
    }

    private void trapPlayer(ServerPlayer player) {
        this.entityData.set(DATA_TRAPPED_PLAYER_ID, player.getId());
        this.trapTicks = TRAP_DURATION_TICKS;
        this.trapCooldown = TRAP_COOLDOWN_TICKS;
        this.entityData.set(DATA_BITING_TICKS, 10);

        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 90, 0, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 85, 4, false, true));

        player.displayClientMessage(Component.translatable("message.frieren_magic.mimic_trapped"), true);

        this.level().playSound(null, this.blockPosition(), SoundEvents.CHEST_CLOSE,
                SoundSource.HOSTILE, 1.1F, 0.55F);
        this.level().playSound(null, this.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK,
                SoundSource.HOSTILE, 1.0F, 0.8F);
        this.level().playSound(null, this.blockPosition(), SoundEvents.WARDEN_NEARBY_CLOSER,
                SoundSource.HOSTILE, 0.9F, 1.1F);

        spawnTrapParticles();
    }

    private void releaseTrappedPlayer() {
        this.entityData.set(DATA_TRAPPED_PLAYER_ID, -1);
        this.trapTicks = 0;
    }

    private void spawnTrapParticles() {
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CRIT,
                    this.getX(), this.getY() + 0.65D, this.getZ(),
                    10, 0.3D, 0.25D, 0.3D, 0.1D);
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    this.getX(), this.getY() + 0.65D, this.getZ(),
                    8, 0.25D, 0.2D, 0.25D, 0.02D);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide) {
            awaken(player);
            if (player instanceof ServerPlayer serverPlayer
                    && !serverPlayer.isCreative()
                    && !serverPlayer.isSpectator()
                    && this.trapCooldown <= 0
                    && !this.isTrappingPlayer()) {
                trapPlayer(serverPlayer);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            this.entityData.set(DATA_BITING_TICKS, 12);
            this.level().playSound(null, this.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK,
                    SoundSource.HOSTILE, 0.9F, 1.0F);

            if (target instanceof ServerPlayer serverPlayer
                    && !serverPlayer.isCreative()
                    && !serverPlayer.isSpectator()
                    && this.trapCooldown <= 0
                    && !this.isTrappingPlayer()) {
                trapPlayer(serverPlayer);
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide) {
            LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
            awaken(attacker);

            // Dañar al mímico ayuda a liberar al jugador atrapado
            if (this.isTrappingPlayer()) {
                this.trapTicks -= Math.max(10, (int) (amount * 4.0F));
                if (this.trapTicks <= 0) {
                    releaseTrappedPlayer();
                }
            }
        }
        return result;
    }

    @Override
    public void die(DamageSource damageSource) {
        if (!this.level().isClientSide) {
            releaseTrappedPlayer();
        }
        super.die(damageSource);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("Awakened", this.isAwakened());
        compound.putInt("TrapCooldown", this.trapCooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.setAwakened(compound.getBoolean("Awakened"));
        this.trapCooldown = compound.getInt("TrapCooldown");
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return this.isAwakened() ? SoundEvents.WOOD_STEP : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.WOOD_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOOD_BREAK;
    }
}
