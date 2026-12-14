package com.frieren.magic.spell;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class SeeThroughSpell implements Spell {
    @Override
    public String getId() {
        return "see_through";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.see_through");
    }

    @Override
    public float getManaCost() {
        return 25.0f;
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

        double radius = 48.0;
        AABB detectBox = player.getBoundingBox().inflate(radius);
        List<LivingEntity> detected = serverLevel.getEntitiesOfClass(LivingEntity.class, detectBox, e -> e != player && e.isAlive() && e.distanceToSqr(player) <= radius * radius);

        // Otorgar brillo espectral a todas las criaturas para ver sus núcleos de maná a través de muros y tierra
        int duration = 600; // 30 segundos
        for (LivingEntity e : detected) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, duration, 0, false, false, false));
        }

        // Visión nocturna al mago para percibir el flujo mágico en la oscuridad
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, duration, 0, false, false, false));

        // Partículas místicas de percepción sensorial + VFX 3D
        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "see_through", player.position(), player.position(), (float) radius, 32
        );
        serverLevel.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getEyeY(), player.getZ(), 30, 0.5, 0.5, 0.5, 0.1);

        serverLevel.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.8f, 1.6f);
        player.displayClientMessage(Component.literal("§b👁 'Percepción de Maná': " + detected.size() + " firmas mágicas reveladas a través de la materia."), true);
    }
}
