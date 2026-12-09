package com.frieren.magic.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class WaldgoseSpell implements Spell {
    @Override
    public boolean isSustained() {
        return true;
    }

    @Override
    public float getManaCostPerTick() {
        return 1.15f;
    }

    @Override
    public void tickSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        WaldgoseTornadoManager.startOrSteerSustained(player, serverLevel, eyePos, look);

        if (activeTicks == 0) {
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 2.2f, 0.72f);
        }
    }

    @Override
    public void onReleaseSustained(ServerPlayer player, Level level, int activeTicks) {
        if (level.isClientSide) return;
        WaldgoseTornadoManager.releaseSustained(player);
    }

    @Override
    public String getId() {
        return "waldgose";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.waldgose");
    }

    @Override
    public float getManaCost() {
        return 35.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 6;
    }

    @Override
    public int getMaxChargeTicks() {
        return 45;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        WaldgoseTornadoManager.spawnDetached(player, serverLevel, eyePos, look);

        serverLevel.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 2.5f, 0.70f);
        serverLevel.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.8f, 0.50f);
    }
}
