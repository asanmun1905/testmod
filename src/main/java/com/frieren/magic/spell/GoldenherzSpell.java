package com.frieren.magic.spell;

import com.frieren.magic.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Hechizo Goldenherz (Corazón Dorado) - Magia de curación de Heiter.
 * Canónico: Heiter era el curandero del grupo de Himmel, especialista en magia de luz y sanación.
 * Basado en el hechizo de curación que usa en el manga para sanar a Fern y otros.
 * Cura al jugador y a aliados cercanos basado en la carga del hechizo.
 */
public class GoldenherzSpell implements Spell {

    @Override
    public String getId() {
        return "goldenherz";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.goldenherz");
    }

    @Override
    public float getManaCost() {
        return 20.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 15;
    }

    @Override
    public int getMaxChargeTicks() {
        return 80;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        var profile = player.getData(ModAttachments.PROFILE);
        int masteryLevel = profile.getSpellMasteryLevel("goldenherz");

        // Curación basada en carga: 4-20 corazones (8-40 HP)
        float chargeRatio = (float) chargeTicks / getMaxChargeTicks();
        float healing = (4.0f + chargeRatio * 16.0f) * (1.0f + masteryLevel * 0.3f);

        // Radio de curación de aliados
        double radius = 3.0 + masteryLevel * 2.0;

        // Curar al jugador
        player.heal(healing);

        // Partículas de curación en el jugador
        serverLevel.sendParticles(ParticleTypes.HEART,
                player.getX(), player.getY() + 1.5, player.getZ(),
                12, 0.5, 0.5, 0.5, 0.1);
        serverLevel.sendParticles(ParticleTypes.GLOW,
                player.getX(), player.getY() + 1.0, player.getZ(),
                20, 0.4, 0.4, 0.4, 0.05);

        // Curar aliados cercanos (otros jugadores)
        AABB area = player.getBoundingBox().inflate(radius);
        List<Entity> allies = serverLevel.getEntities(player, area,
                e -> e instanceof net.minecraft.world.entity.player.Player);

        int healed = 0;
        for (Entity entity : allies) {
            if (entity instanceof net.minecraft.world.entity.player.Player ally) {
                ally.heal(healing * 0.6f); // Aliados reciben 60% de la curación
                serverLevel.sendParticles(ParticleTypes.HEART,
                        ally.getX(), ally.getY() + 1.5, ally.getZ(),
                        8, 0.3, 0.3, 0.3, 0.1);
                healed++;
            }
        }

        // Sonido de curación y VFX 3D
        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "goldenherz", player.position(), player.position(), (float) radius, 22
        );
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.7f);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.5f);

        // Efecto de regeneración temporal con maestría
        if (masteryLevel >= 2) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.REGENERATION,
                    100 + masteryLevel * 60, 1, false, true));
        }

        String msg = healed > 0
                ? String.format("§a[Goldenherz: §f+%.1f HP curados§a + §f%d aliado(s)§a]", healing, healed)
                : String.format("§a[Goldenherz: §f+%.1f HP curados§a]", healing);
        player.displayClientMessage(Component.literal(msg), true);

        profile.addSpellXp("goldenherz", (int)(10 + healing / 2 + healed * 3));
        player.setData(ModAttachments.PROFILE, profile);
    }
}
