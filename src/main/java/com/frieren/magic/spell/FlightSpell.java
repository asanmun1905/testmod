package com.frieren.magic.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Magia de Vuelo (Flügel): habilidad innata desbloqueada en Mago de Primer Rango.
 * No ocupa hueco de hechizo y se activa libremente con la tecla [V].
 */
public class FlightSpell implements Spell {

    @Override
    public String getId() {
        return "flight";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.flight");
    }

    @Override
    public float getManaCost() {
        return 0.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 0;
    }

    @Override
    public int getMaxChargeTicks() {
        return 0;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        FlightManager.toggleFlight(player);
    }
}
