package com.frieren.magic.spell;

import com.frieren.magic.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Hechizo de Percepción de Mímico (Mikheil / Detecting Mimic Spell).
 * Canónico: Hechizo detecta si un cofre es un Mímico o genuino.
 * En el mod: Muestra información sobre todos los Mímicos en un radio de 15 bloques.
 * Si hay Mímicos, los resalta con partículas rojas; si no hay, mensaje de zona segura.
 * También detecta entidades hostiles que están ocultas o inmóviles.
 */
public class MimicDetectionSpell implements Spell {

    @Override
    public String getId() {
        return "mimic_detection";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.mimic_detection");
    }

    @Override
    public float getManaCost() {
        return 8.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 5;
    }

    @Override
    public int getMaxChargeTicks() {
        return 20;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        var profile = player.getData(ModAttachments.PROFILE);
        int masteryLevel = profile.getSpellMasteryLevel("mimic_detection");
        double radius = 10.0 + masteryLevel * 5.0; // 15, 20, o 25

        AABB searchArea = player.getBoundingBox().inflate(radius);

        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "mimic_detection", player.position(), player.position(), (float) radius, 18
        );

        // Buscar Mímicos
        List<Entity> suspects = serverLevel.getEntities(player, searchArea,
                e -> e instanceof com.frieren.magic.entity.MimicEntity ||
                     (e instanceof Monster && !e.isAlive()));

        // Buscar mímicos específicamente
        List<com.frieren.magic.entity.MimicEntity> mimics = serverLevel.getEntities(player, searchArea,
                e -> e instanceof com.frieren.magic.entity.MimicEntity)
                .stream()
                .map(e -> (com.frieren.magic.entity.MimicEntity) e)
                .toList();

        if (mimics.isEmpty()) {
            // Área segura
            player.displayClientMessage(
                    Component.literal("§a[Percepción Mágica: §f¡Área segura! No se detectan Mímicos§a]"), true);

            // Partículas verdes de zona segura
            serverLevel.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    player.getX(), player.getY() + 1.5, player.getZ(),
                    15, 0.5, 0.5, 0.5, 0.1
            );
        } else {
            // ¡Mímicos detectados!
            player.displayClientMessage(
                    Component.literal("§c[¡ALERTA! Se detectan §f" + mimics.size() +
                            " Mímico(s)§c en un radio de §f" + (int)radius + " bloques§c]"), true);

            // Resaltar cada Mímico con partículas rojas
            for (com.frieren.magic.entity.MimicEntity mimic : mimics) {
                // Forzar despertar si el jugador tiene maestría 2+
                if (masteryLevel >= 2 && !mimic.isAwakened()) {
                    mimic.awaken(null);
                }

                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.FLAME,
                        mimic.getX(), mimic.getY() + 1.0, mimic.getZ(),
                        20, 0.3, 0.5, 0.3, 0.05
                );
                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.CRIT,
                        mimic.getX(), mimic.getY() + 0.5, mimic.getZ(),
                        10, 0.2, 0.2, 0.2, 0.1
                );

                double dist = player.distanceTo(mimic);
                player.displayClientMessage(
                        Component.literal(String.format("  §c→ Mímico a §f%.1f bloques §c(%.1f, %.1f, %.1f)",
                                dist, mimic.getX(), mimic.getY(), mimic.getZ())), false);
            }
        }

        // XP por uso del hechizo
        profile.addSpellXp("mimic_detection", 10 + mimics.size() * 5);
        player.setData(ModAttachments.PROFILE, profile);
    }
}
