package com.frieren.magic.spell;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Jilwer: Magia de impulso de velocidad extrema de Laufen.
 * Impulsa instantáneamente al jugador en la dirección de la mirada dejando una estela de post-imagen.
 */
public class JilwerSpell implements Spell {
    private static final double DASH_SPEED = 2.2;

    @Override
    public String getId() {
        return "jilwer";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.jilwer");
    }

    @Override
    public float getManaCost() {
        return 20.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 2;
    }

    @Override
    public int getMaxChargeTicks() {
        return 10;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        Vec3 origin = player.position();
        Vec3 look = player.getLookAngle().normalize();

        player.setDeltaMovement(look.scale(DASH_SPEED));
        player.hurtMarked = true;
        player.fallDistance = 0.0f;

        if (level instanceof ServerLevel serverLevel) {
            // Estela de partículas de post-imagen de maná
            for (int i = 0; i < 8; i++) {
                Vec3 trailPos = origin.add(0.0, 0.9, 0.0).add(look.scale(i * 0.45));
                serverLevel.sendParticles(
                        ParticleTypes.CLOUD,
                        trailPos.x, trailPos.y, trailPos.z,
                        3, 0.15, 0.25, 0.15, 0.02
                );
                serverLevel.sendParticles(
                        ParticleTypes.ELECTRIC_SPARK,
                        trailPos.x, trailPos.y, trailPos.z,
                        5, 0.2, 0.35, 0.2, 0.05
                );
            }

            com.frieren.magic.network.ModNetworking.sendSpellVfx(
                    serverLevel, "jilwer",
                    origin.add(0.0, 0.9, 0.0),
                    origin.add(0.0, 0.9, 0.0).add(look.scale(5.0)),
                    1.0f, 12
            );

            serverLevel.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_RIPTIDE_3.value(),
                    SoundSource.PLAYERS,
                    1.2f,
                    1.6f
            );
        }
    }
}
