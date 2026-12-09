package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Hechizo Himmelsnacht (Noche de Himmel) - Gran hechizo de luz y barrera.
 * Inspirado en la magia protectora de Heiter, el sacerdote del grupo de Himmel.
 * Crea un área de luz sagrada que ilumina la zona y repele a los no-muertos.
 * Nombre canónico: referenciado en el manga como magia de luz divina de los clérigos.
 * En el mundo de Frieren, los sacerdotes usan magia de luz para combatir demonios.
 */
public class HimmelsnachtSpell implements Spell {

    @Override
    public String getId() {
        return "himmelsnacht";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.himmelsnacht");
    }

    @Override
    public float getManaCost() {
        return 25.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 20;
    }

    @Override
    public int getMaxChargeTicks() {
        return 60;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        var profile = player.getData(ModAttachments.PROFILE);
        int masteryLevel = profile.getSpellMasteryLevel("himmelsnacht");

        // Duración basada en carga y maestría: 10-30 segundos
        float chargeRatio = (float) chargeTicks / getMaxChargeTicks();
        int durationTicks = (int)(200 + chargeRatio * 400) * (1 + masteryLevel / 2);

        // Radio de efecto
        double radius = 8.0 + masteryLevel * 3;

        // Partículas de invocación (lluvia de luz descendente)
        for (int i = 0; i < 50; i++) {
            double angle = i * (Math.PI * 2 / 50);
            double px = player.getX() + Math.cos(angle) * radius;
            double pz = player.getZ() + Math.sin(angle) * radius;
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    px, player.getY() + 10, pz,
                    1, 0, -0.5, 0, 0.1);
        }

        // Columna de luz central
        for (int y = 0; y <= 15; y++) {
            serverLevel.sendParticles(ParticleTypes.GLOW,
                    player.getX(), player.getY() + y, player.getZ(),
                    5, 0.5, 0, 0.5, 0.05);
        }

        // Daño a no-muertos en el área
        AABB area = player.getBoundingBox().inflate(radius);
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != player && isUndead(e));

        int damaged = 0;
        for (LivingEntity target : targets) {
            float dmg = 6.0f + masteryLevel * 3;
            // Daño extra a más distancia del centro (como onda expansiva)
            double distFactor = target.distanceTo(player) / radius;
            dmg *= (1.0f - (float)distFactor * 0.3f);

            MagicPractice.hit(player, target, level.damageSources().magic(), dmg);
            // Knockback hacia afuera
            Vec3 dir = target.position().subtract(player.position()).normalize();
            target.addDeltaMovement(dir.scale(0.5 + masteryLevel * 0.3));

            // Partícula de impacto
            serverLevel.sendParticles(ParticleTypes.FLASH,
                    target.getX(), target.getY() + 1, target.getZ(),
                    5, 0.3, 0.3, 0.3, 0.1);
            damaged++;
        }

        // Sonido y VFX 3D
        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "himmelsnacht", player.position(), player.position(), (float) radius, 25
        );
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f, 1.0f);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.8f);

        // Dar efecto Night Vision al jugador (luz sagrada)
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.NIGHT_VISION, durationTicks, 0, false, true));

        String msg;
        if (damaged > 0) {
            msg = "§e[Himmelsnacht: §f" + damaged + " no-muertos repelidos§e] §6¡Por Himmel!";
        } else {
            msg = "§e[Himmelsnacht: §fLuz sagrada ilumina el área§e]";
        }
        player.displayClientMessage(Component.literal(msg), true);

        profile.addSpellXp("himmelsnacht", 20 + damaged * 5);
        player.setData(ModAttachments.PROFILE, profile);
    }

    private boolean isUndead(LivingEntity entity) {
        return entity instanceof net.minecraft.world.entity.monster.Zombie ||
               entity instanceof net.minecraft.world.entity.monster.Skeleton ||
               entity instanceof net.minecraft.world.entity.monster.WitherSkeleton ||
               entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
               entity instanceof net.minecraft.world.entity.monster.Phantom ||
               entity instanceof net.minecraft.world.entity.monster.Drowned ||
               entity instanceof net.minecraft.world.entity.monster.Husk;
    }
}
