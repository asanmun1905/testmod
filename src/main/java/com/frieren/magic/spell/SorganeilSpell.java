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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SorganeilSpell implements Spell {
    @Override
    public String getId() {
        return "sorganeil";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.sorganeil");
    }

    @Override
    public float getManaCost() {
        return 48.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 15;
    }

    @Override
    public int getMaxChargeTicks() {
        return 60;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double maxDist = 28.0;

        BlockHitResult blockHit = level.clip(new ClipContext(eyePos, eyePos.add(look.scale(maxDist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double actualReach = (blockHit.getType() != HitResult.Type.MISS) ? eyePos.distanceTo(blockHit.getLocation()) : maxDist;

        // Buscar el objetivo vivo más cercano alineado con la mirada
        LivingEntity capturedTarget = null;
        double bestAngle = 0.95; // Cono estrecho de contacto visual estricto

        AABB searchBox = new AABB(eyePos, eyePos.add(look.scale(actualReach))).inflate(2.0);
        List<LivingEntity> potential = serverLevel.getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());

        for (LivingEntity e : potential) {
            Vec3 toEntity = e.getBoundingBox().getCenter().subtract(eyePos).normalize();
            double dot = look.dot(toEntity);
            if (dot > bestAngle) {
                bestAngle = dot;
                capturedTarget = e;
            }
        }

        if (capturedTarget != null) {
            // Parálisis total por atadura de maná: Slowness 255 (inmovilizado), Jump Boost 128 (no salta), Weakness 255 (no ataca)
            int bindTicks = 120; // 6 segundos de parálisis absoluta
            capturedTarget.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, bindTicks, 255, false, false, true));
            capturedTarget.addEffect(new MobEffectInstance(MobEffects.JUMP, bindTicks, 128, false, false, false));
            capturedTarget.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, bindTicks, 255, false, false, false));
            capturedTarget.setDeltaMovement(0, 0, 0);

            // Cintas de atadura de maná sombrío
            Vec3 targetPos = capturedTarget.position();
            for (int i = 0; i < 40; i++) {
                double angle = (i / 40.0) * Math.PI * 4.0;
                double radius = 0.8;
                double px = targetPos.x + Math.cos(angle) * radius;
                double py = targetPos.y + (i / 40.0) * capturedTarget.getBbHeight();
                double pz = targetPos.z + Math.sin(angle) * radius;

                serverLevel.sendParticles(ParticleTypes.PORTAL, px, py, pz, 2, 0.02, 0.02, 0.02, 0.05);
                serverLevel.sendParticles(ParticleTypes.SMOKE, px, py, pz, 1, 0.01, 0.01, 0.01, 0.01);
            }

            com.frieren.magic.network.ModNetworking.sendSpellVfx(
                    serverLevel, "sorganeil", eyePos, targetPos,
                    Math.max(0.65f, capturedTarget.getBbWidth() * 0.85f), 40
            );

            serverLevel.playSound(null, capturedTarget.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 2.0f, 1.4f);
            player.displayClientMessage(Component.literal("§8⛓ 'Sorganeil': ¡Objetivo aprisionado en tu línea de visión!"), true);
        } else {
            player.displayClientMessage(Component.literal("§7[Sorganeil: No hay objetivo en tu campo de visión]"), true);
        }
    }
}
