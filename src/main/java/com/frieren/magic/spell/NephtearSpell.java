package com.frieren.magic.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Nephtear (Flechas / Lanzas de Hielo - Lawine).
 * Invoca lanzas de hielo en rombo flotando alrededor del lanzador y las dispara a gran velocidad.
 */
public class NephtearSpell implements Spell {

    @Override
    public String getId() {
        return "nephtear";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.nephtear");
    }

    @Override
    public float getManaCost() {
        return 30.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 4;
    }

    @Override
    public int getMaxChargeTicks() {
        return 30;
    }

    @Override
    public boolean isSustained() {
        return true;
    }

    @Override
    public float getManaCostPerTick() {
        return 1.25f;
    }

    @Override
    public void tickSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        NephtearManager.startOrTickSustained(player, serverLevel, activeTicks);
    }

    @Override
    public void onReleaseSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        NephtearManager.stopForCaster(player);
        if (activeTicks < 10) {
            NephtearManager.fireQuickVolley(player, serverLevel, 6);
        }
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        NephtearManager.fireQuickVolley(player, serverLevel, 6);
    }
    @Override
    public void onCancelSustained(ServerPlayer player, Level level, int activeTicks) {
        NephtearManager.stopForCaster(player);
    }
}
