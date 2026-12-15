package com.frieren.magic.spell;

import net.minecraft.core.particles.DustParticleOptions;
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
import org.joml.Vector3f;

import java.util.List;

/**
 * Reelseiden: Magia de corte casi invisible de Übel.
 * Corta frontalmente hasta 6 bloques ignorando la armadura del objetivo.
 */
public class ReelseidenSpell implements Spell {
    private static final double RANGE = 6.0;
    private static final float DAMAGE = 26.0f;
    private static final DustParticleOptions TURQUOISE_CUT_PARTICLE =
            new DustParticleOptions(new Vector3f(0.1f, 0.92f, 0.85f), 1.2f);

    @Override
    public String getId() {
        return "reelseiden";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.reelseiden");
    }

    @Override
    public float getManaCost() {
        return 22.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 4;
    }

    @Override
    public int getMaxChargeTicks() {
        return 20;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        AABB searchBox = player.getBoundingBox()
                .expandTowards(look.scale(RANGE))
                .inflate(1.5);

        List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity != player && entity.isAlive()
        );

        var struckBarriers = new java.util.HashSet<LivingEntity>();
        var contacts = new java.util.ArrayList<BarrierPlane.Contact>();
        for (LivingEntity target : candidates) {
            Vec3 targetCenter = target.getBoundingBox().getCenter();
            Vec3 toTarget = targetCenter.subtract(eyePos);
            double forwardDist = toTarget.dot(look);

            if (forwardDist >= 0.0 && forwardDist <= RANGE + 0.5) {
                Vec3 closestOnRay = eyePos.add(look.scale(forwardDist));
                double lateralDist = targetCenter.distanceTo(closestOnRay);
                double hitRadius = (target.getBbWidth() * 0.5) + 1.35;

                if (lateralDist <= hitRadius) {
                    var shield = BarrierPlane.first(level, player, eyePos, targetCenter, 1);
                    if (shield != null) {
                        if (struckBarriers.add(shield.owner())) contacts.add(shield);
                        continue;
                    }
                    DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().magic(), DAMAGE);
                    serverLevel.sendParticles(
                            ParticleTypes.SWEEP_ATTACK,
                            targetCenter.x, targetCenter.y, targetCenter.z,
                            2, 0.25, 0.2, 0.25, 0.0
                    );
                    serverLevel.sendParticles(
                            TURQUOISE_CUT_PARTICLE,
                            targetCenter.x, targetCenter.y, targetCenter.z,
                            12, 0.35, 0.4, 0.35, 0.04
                    );
                }
            }
        }

        for (var shield : contacts) DefensiveBarrierSpell.absorb(serverLevel, shield, "reelseiden", DAMAGE * .2f);

        // Partículas afiladas de corte frontal en arco turquesa/cian
        // VFX mejorado: múltiples arcos de corte (como en la serie, Übel corta en 3 dimensiones)
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        // 3 arcos de corte diagonal cruzado
        for (int arc = 0; arc < 3; arc++) {
            double arcAngle = arc * (Math.PI * 2.0 / 3.0); // 120° entre cada arco
            Vec3 perpDir = right.scale(Math.cos(arcAngle)).add(up.scale(Math.sin(arcAngle)));

            for (int step = 0; step <= 16; step++) {
                double t = (step / 16.0) * 2.0 - 1.0; // -1 a +1
                double alongBeam = RANGE * 0.5 + (step / 16.0) * RANGE * 0.5;
                Vec3 pos = eyePos.add(look.scale(alongBeam)).add(perpDir.scale(t * 1.6));

                serverLevel.sendParticles(
                        TURQUOISE_CUT_PARTICLE,
                        pos.x, pos.y, pos.z,
                        2, 0.04, 0.04, 0.04, 0.02
                );
            }
        }

        // Arco de sweep central más intenso
        Vec3 slashOrigin = eyePos.add(look.scale(2.2));
        serverLevel.sendParticles(
                ParticleTypes.SWEEP_ATTACK,
                slashOrigin.x, slashOrigin.y, slashOrigin.z,
                3, 0.0, 0.0, 0.0, 0.0
        );

        // Distorsión de aire: partículas casi transparentes simulando corte de espacio
        for (int step = 1; step <= 12; step++) {
            double dist = (RANGE / 12.0) * step;
            Vec3 pos = eyePos.add(look.scale(dist));
            serverLevel.sendParticles(
                    ParticleTypes.POOF,
                    pos.x, pos.y, pos.z,
                    1, 0.1, 0.1, 0.1, 0.0
            );
        }

        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                serverLevel, "reelseiden", eyePos, eyePos.add(look.scale(RANGE)), (float) RANGE, 10
        );

        serverLevel.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                1.4f,
                1.35f
        );
    }
}
