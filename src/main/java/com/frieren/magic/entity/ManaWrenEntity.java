package com.frieren.magic.entity;

import com.frieren.magic.mana.ManaData;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModAttachments;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.util.AirRandomPos;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class ManaWrenEntity extends Parrot {
    private static final float RESTORED_MANA = 15.0F;
    private static final int PULSE_COOLDOWN_TICKS = 20 * 20;
    private long nextPulseTime;

    public ManaWrenEntity(EntityType<? extends ManaWrenEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        goalSelector.addGoal(2, new FleeVisibleManaGoal());
        goalSelector.addGoal(3, new WaterAvoidingRandomFlyingGoal(this, 0.85));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 5.0F));
    }

    private static boolean hasVisibleMana(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
                && !player.getData(ModAttachments.MANA).isSuppressing();
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty() || !isAlive()) {
            return InteractionResult.PASS;
        }
        if (!(level() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        ManaData mana = player.getData(ModAttachments.MANA);
        if (!mana.isSuppressing() || mana.getCurrentMana() >= mana.getMaxMana() || level.getGameTime() < nextPulseTime) {
            long seconds = (nextPulseTime - level.getGameTime() + 19) / 20;
            player.displayClientMessage(!mana.isSuppressing() ? Component.translatable("message.frieren_magic.wren.visible")
                    : mana.getCurrentMana() >= mana.getMaxMana() ? Component.translatable("message.frieren_magic.wren.full")
                    : Component.translatable("message.frieren_magic.wren.rest", seconds), true);
            return InteractionResult.PASS;
        }

        float previous = mana.getCurrentMana();
        mana.addMana(RESTORED_MANA);
        nextPulseTime = level.getGameTime() + PULSE_COOLDOWN_TICKS;
        if (player instanceof ServerPlayer serverPlayer) {
            ModNetworking.syncManaToPlayer(serverPlayer);
            com.frieren.magic.event.FrierenJourney.onWrenPulse(serverPlayer);
            serverPlayer.displayClientMessage(Component.translatable("message.frieren_magic.wren.pulse",
                    java.math.BigDecimal.valueOf(mana.getCurrentMana() - previous)
                            .setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()), true);
        }
        level.sendParticles(ParticleTypes.GLOW, getX(), getY() + getBbHeight() / 2.0, getZ(), 12,
                0.24, 0.18, 0.24, 0.05);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.45F);
        return InteractionResult.CONSUME;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("NextManaPulse", nextPulseTime);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        nextPulseTime = tag.getLong("NextManaPulse");
    }

    private class FleeVisibleManaGoal extends Goal {
        private Player threat;
        private Path escapePath;

        FleeVisibleManaGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            threat = level().getNearestPlayer(getX(), getY(), getZ(), 8.0,
                    entity -> entity instanceof Player player && hasVisibleMana(player));
            if (threat == null) {
                return false;
            }
            Vec3 away = position().add(position().subtract(threat.position()));
            Vec3 destination = AirRandomPos.getPosTowards(ManaWrenEntity.this, 12, 2, 3, away, Math.PI / 3.0);
            if (destination == null) {
                return false;
            }
            escapePath = getNavigation().createPath(destination.x, destination.y, destination.z, 1);
            return escapePath != null && escapePath.canReach();
        }

        @Override
        public boolean canContinueToUse() {
            return threat != null && hasVisibleMana(threat) && !getNavigation().isDone();
        }

        @Override
        public void start() {
            getNavigation().moveTo(escapePath, 1.6);
        }

        @Override
        public void stop() {
            getNavigation().stop();
            threat = null;
            escapePath = null;
        }
    }
}
