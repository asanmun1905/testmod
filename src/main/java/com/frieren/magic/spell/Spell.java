package com.frieren.magic.spell;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

public interface Spell {
    String getId();
    Component getDisplayName();
    float getManaCost();
    int getMinChargeTicks();
    int getMaxChargeTicks();

    /**
     * Ejecuta el hechizo según el tiempo que el jugador pasó canalizando (visualizando el hechizo).
     * @param player El mago que lanza el hechizo.
     * @param level El mundo del servidor.
     * @param chargeTicks Ticks de carga completados.
     */
    void cast(ServerPlayer player, Level level, int chargeTicks);

    /**
     * Si true, el hechizo se mantiene activo continuamente mientras el jugador sostiene el clic derecho
     * (rayos, chorros de fuego, tornados, descargas eléctricas), consumiendo maná por tick.
     */
    default boolean isSustained() {
        return false;
    }

    /**
     * Coste de maná por tick mientras se mantiene un hechizo continuo.
     */
    default float getManaCostPerTick() {
        return 1.25f;
    }

    /**
     * Ejecutado cada tick en el servidor mientras el hechizo continuo está activo.
     */
    default void tickSustained(ServerPlayer player, Level level, int activeTicks) {
    }

    /**
     * Ejecutado en el servidor cuando el jugador suelta el botón tras mantener un hechizo continuo.
     */
    default void onReleaseSustained(ServerPlayer player, Level level, int activeTicks) {
    }
    /** Clears sustained state when the staff use ends without a valid release. */
    default void onCancelSustained(ServerPlayer player, Level level, int activeTicks) {
        onReleaseSustained(player, level, activeTicks);
    }
}
