package com.frieren.magic.spell;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class BlackHoleSpell implements Spell {

    private static final Map<UUID, Integer> CHARGE_TICKS = new ConcurrentHashMap<>();

    @Override
    public String getId() {
        return "black_hole";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.black_hole");
    }

    @Override
    public float getManaCost() {
        return 45.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 5;
    }

    @Override
    public int getMaxChargeTicks() {
        return 80;
    }

    @Override
    public boolean isSustained() {
        return true;
    }

    @Override
    public float getManaCostPerTick() {
        return 2.2f;
    }

    public static float computeRsForTicks(int activeTicks) {
        float growth = Math.min(1.0f, Math.max(0.0f, activeTicks / 80.0f));
        return 0.14f + growth * 2.14f; // Starts smaller than 1 block (0.14) and grows up to massive (2.28)
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 startCenter = eyePos.add(look.scale(5.5));
        float rs = computeRsForTicks(chargeTicks);
        BlackHoleManager.launch(player, serverLevel, startCenter, look, rs);

        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.8f, 0.45f);
    }

    @Override
    public void tickSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        CHARGE_TICKS.put(player.getUUID(), activeTicks);
        float rs = computeRsForTicks(activeTicks);

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        // Distance scales slightly with size so the growing black hole stays comfortably in view
        Vec3 center = eyePos.add(look.scale(4.5 + rs * 2.2));

        if (activeTicks == 0) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0f, 0.45f);
        }

        // Aggressive pull, core damage, and block consumption scaling with current Rs (never hurts owner)
        BlackHoleManager.applyGravitationalEffects(serverLevel, player.getUUID(), center, rs, activeTicks);
    }

    @Override
    public void onReleaseSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        int heldTicks = CHARGE_TICKS.getOrDefault(player.getUUID(), activeTicks);
        CHARGE_TICKS.remove(player.getUUID());

        float rs = computeRsForTicks(heldTicks);
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 startCenter = eyePos.add(look.scale(4.5 + rs * 2.2));

        BlackHoleManager.launch(player, serverLevel, startCenter, look, rs);

        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0f, 0.5f);
    }
    @Override
    public void onCancelSustained(ServerPlayer player, Level level, int activeTicks) {
        CHARGE_TICKS.remove(player.getUUID());
    }
}
