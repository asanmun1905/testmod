package com.frieren.magic.spell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class JudradjimSpell implements Spell {
    @Override
    public boolean isSustained() {
        return true;
    }

    @Override
    public float getManaCostPerTick() {
        return 1.85f;
    }

    @Override
    public int getMinChargeTicks() {
        return 3;
    }

    @Override
    public void tickSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        if (activeTicks == 0) {
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 2.0f, 1.1f);
        } else if (activeTicks % 10 == 0) {
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.8f, 0.75f);
        }

        // Continuous electric arc damage every 3 ticks while holding right-click
        if (activeTicks > 0 && activeTicks % 3 == 0) {
            Vec3 eyePos = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            if (right.lengthSqr() < 0.01) right = new Vec3(1, 0, 0);
            else right = right.normalize();

            Vec3 staffTip = eyePos.add(look.scale(1.2)).add(right.scale(0.32)).add(0, -0.1, 0);
            Vec3 reach = eyePos.add(look.scale(64.0));
            BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 limit = hit.getLocation();
            var shield = BarrierPlane.firstFromMuzzle(player, eyePos, staffTip, limit, look, 1, 0);
            if (shield != null && shield.point().subtract(staffTip).dot(look) <= 0) {
                DefensiveBarrierSpell.absorb(serverLevel, shield, "judradjim", 2f);
                return;
            }
            if (limit.subtract(staffTip).dot(look) <= 0) return;
            if (shield != null) limit = shield.point();
            double distance = staffTip.distanceTo(limit);
            if (distance < .01) return;
            double length = BeamTiming.front(distance, activeTicks, BeamTiming.LIGHTNING);
            Vec3 targetPos = staffTip.lerp(limit, length / distance);

            AABB beamBox = new AABB(staffTip, targetPos).inflate(2.5);
            List<LivingEntity> beamTargets = serverLevel.getEntitiesOfClass(LivingEntity.class, beamBox,
                    e -> e != player && e.isAlive()
                            && (shield == null || shield.inFront(e.getBoundingBox().getCenter()))
                            && e.position().subtract(targetPos).dot(look) <= 0 && isNearSegment(e.position(), staffTip, targetPos, 2.6));
            for (LivingEntity target : beamTargets) {
                DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().lightningBolt(), 9.0f);
                target.invulnerableTime = 0;
            }

            if (length < distance) return;
            if (shield != null) {
                DefensiveBarrierSpell.absorb(serverLevel, shield, "judradjim", 2f);
                return;
            }
            float radius = 6.5f;
            int arrival = Math.max(3, (int)Math.ceil(distance / BeamTiming.LIGHTNING / 3) * 3);
            if ((activeTicks - arrival) % 12 == 0) {
                com.frieren.magic.network.ModNetworking.sendSpellVfx(serverLevel, "judradjim_impact",
                        targetPos, targetPos, radius, 11);
                serverLevel.playSound(null, targetPos.x, targetPos.y, targetPos.z,
                        net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.4f);
            }
            AABB impactArea = new AABB(targetPos.x - radius, targetPos.y - radius, targetPos.z - radius,
                    targetPos.x + radius, targetPos.y + radius, targetPos.z + radius);
            for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, impactArea, e -> e != player && e.isAlive())) {
                com.frieren.magic.spell.DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().lightningBolt(), 7.5f);
                target.setRemainingFireTicks(60);
            }

            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, targetPos.x, targetPos.y + 0.5, targetPos.z, 8, 1.2, 1.0, 1.2, 0.15);
        }
    }
    private static final DustParticleOptions PURPLE_LIGHTNING =
            new DustParticleOptions(new Vector3f(0.72f, 0.18f, 1.0f), 1.8f);
    private static final DustParticleOptions DEEP_VIOLET =
            new DustParticleOptions(new Vector3f(0.40f, 0.02f, 0.88f), 1.4f);
    private static final DustParticleOptions ELECTRIC_CORE =
            new DustParticleOptions(new Vector3f(0.95f, 0.85f, 1.0f), 1.0f);

    @Override
    public String getId() {
        return "judradjim";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.judradjim");
    }

    @Override
    public float getManaCost() {
        return 45.0f;
    }

    @Override
    public int getMaxChargeTicks() {
        return 70;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 right = look.cross(up).normalize();
        if (right.lengthSqr() < 0.01) {
            right = new Vec3(1, 0, 0);
        }

        // Posición de la punta del báculo frente al jugador
        Vec3 staffTip = eyePos.add(look.scale(0.85)).add(right.scale(0.35)).add(0, -0.15, 0);

        // Raycast al objetivo (hasta 64 bloques de alcance)
        Vec3 reach = eyePos.add(look.scale(64.0));
        BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 targetPos = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;

        var shield = BarrierPlane.firstFromMuzzle(player, eyePos, staffTip, targetPos, look, 1, 0);
        Vec3 end = shield == null ? targetPos : shield.point();
        Vec3 visualStart = end.subtract(staffTip).dot(look) > 0 ? staffTip : eyePos;
        com.frieren.magic.network.ModNetworking.sendSpellVfx(serverLevel, "judradjim", visualStart, end, shield == null ? 8 : 0, 22);
        BeamArrival.schedule(player, () -> {
            Vec3 arrivalEnd = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getLocation();
            var contact = BarrierPlane.firstFromMuzzle(player, eyePos, staffTip, arrivalEnd, look, 1, 0);
            if (contact != null) DefensiveBarrierSpell.absorb(serverLevel, contact, "judradjim", 9);
            else if (arrivalEnd.subtract(staffTip).dot(look) > 0) impact(player, serverLevel, staffTip, arrivalEnd, look);
        });
    }

    private void impact(ServerPlayer player, ServerLevel serverLevel, Vec3 staffTip, Vec3 targetPos, Vec3 look) {
        Random random = new Random();

        // 1. Rayo principal morado desde la punta del báculo hasta el objetivo
        spawnLightningBranch(serverLevel, staffTip, targetPos, 24, 0.65f, random, true);

        // 2. Tres ramificaciones secundarias eléctricas que serpentean y estallan
        for (int i = 0; i < 3; i++) {
            Vec3 forkStart = staffTip.add(look.scale(random.nextDouble() * 4.0));
            Vec3 offset = new Vec3(
                    (random.nextDouble() - 0.5) * 4.0,
                    (random.nextDouble() - 0.5) * 4.0,
                    (random.nextDouble() - 0.5) * 4.0
            );
            Vec3 forkEnd = targetPos.add(offset);
            spawnLightningBranch(serverLevel, forkStart, forkEnd, 18, 1.1f, random, false);
        }

        // 3. Daño de perforación a lo largo de la trayectoria del rayo
        AABB beamBoundingBox = new AABB(staffTip, targetPos).inflate(1.8);
        List<LivingEntity> beamTargets = serverLevel.getEntitiesOfClass(LivingEntity.class, beamBoundingBox,
                e -> e != player && isNearSegment(e.position(), staffTip, targetPos, 2.0));
        for (LivingEntity target : beamTargets) {
            com.frieren.magic.spell.DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().lightningBolt(), 18.0f);
        }

        // 4. Cataclismo e impacto final en el objetivo
        float radius = 8.0f;
        AABB impactArea = new AABB(targetPos.x - radius, targetPos.y - radius, targetPos.z - radius,
                targetPos.x + radius, targetPos.y + radius, targetPos.z + radius);

        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, impactArea, e -> e != player);
        for (LivingEntity target : targets) {
            com.frieren.magic.spell.DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().lightningBolt(), 30.0f);
            target.setRemainingFireTicks(100);
        }

        // 5. Efectos visuales de explosión cataclísmica morada
        serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, targetPos.x, targetPos.y + 0.5, targetPos.z, 2, 0, 0, 0, 0);
        serverLevel.sendParticles(ParticleTypes.FLASH, targetPos.x, targetPos.y + 0.5, targetPos.z, 4, 0.5, 0.5, 0.5, 0);

        // Estallido radial de maná morado y chispas eléctricas
        for (int i = 0; i < 60; i++) {
            double theta = random.nextDouble() * 2.0 * Math.PI;
            double phi = random.nextDouble() * Math.PI;
            double speed = 0.3 + random.nextDouble() * 0.7;
            double vx = Math.sin(phi) * Math.cos(theta) * speed;
            double vy = Math.cos(phi) * speed;
            double vz = Math.sin(phi) * Math.sin(theta) * speed;

            serverLevel.sendParticles(PURPLE_LIGHTNING, targetPos.x, targetPos.y + 0.5, targetPos.z, 1, vx, vy, vz, 0.15);
            if (i % 2 == 0) {
                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, targetPos.x, targetPos.y + 0.5, targetPos.z, 1, vx, vy, vz, 0.2);
            }
        }

        // 6. Incendiar levemente bloques en el cráter de impacto si están vacíos
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos firePos = BlockPos.containing(targetPos).offset(dx, 0, dz);
                if (serverLevel.isEmptyBlock(firePos) && !serverLevel.isEmptyBlock(firePos.below())) {
                    serverLevel.setBlockAndUpdate(firePos, Blocks.FIRE.defaultBlockState());
                }
            }
        }

        // 7. Paisaje sonoro demoledor: Rayo de la Diosa y VFX 3D
        serverLevel.playSound(null, BlockPos.containing(targetPos), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 3.0f, 0.65f);
        serverLevel.playSound(null, BlockPos.containing(targetPos), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0f, 0.75f);
        serverLevel.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 2.0f, 1.25f);
    }

    private static void spawnLightningBranch(ServerLevel level, Vec3 start, Vec3 end, int segments, float maxJitter, Random rand, boolean isMainTrunk) {
        Vec3 dir = end.subtract(start);
        double totalDist = dir.length();
        if (totalDist < 0.1) return;

        Vec3 stepVec = dir.scale(1.0 / segments);
        Vec3 prev = start;

        for (int i = 1; i <= segments; i++) {
            Vec3 current;
            if (i == segments) {
                current = end;
            } else {
                Vec3 base = start.add(stepVec.scale(i));
                double jx = (rand.nextDouble() - 0.5) * maxJitter;
                double jy = (rand.nextDouble() - 0.5) * maxJitter;
                double jz = (rand.nextDouble() - 0.5) * maxJitter;
                current = base.add(jx, jy, jz);
            }

            // Interpolación de partículas a lo largo del segmento quebrado
            int subSteps = isMainTrunk ? 4 : 2;
            for (int s = 0; s < subSteps; s++) {
                double t = (double) s / subSteps;
                Vec3 pt = prev.lerp(current, t);

                level.sendParticles(PURPLE_LIGHTNING, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0);
                if (isMainTrunk) {
                    level.sendParticles(ELECTRIC_CORE, pt.x, pt.y, pt.z, 1, 0.01, 0.01, 0.01, 0);
                    if (s == 0) {
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pt.x, pt.y, pt.z, 1, 0.03, 0.03, 0.03, 0.02);
                    }
                } else {
                    level.sendParticles(DEEP_VIOLET, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0);
                }
            }

            prev = current;
        }
    }

    private static boolean isNearSegment(Vec3 p, Vec3 a, Vec3 b, double threshold) {
        Vec3 ab = b.subtract(a);
        Vec3 ap = p.subtract(a);
        double abLenSq = ab.lengthSqr();
        if (abLenSq < 1e-6) return ap.length() <= threshold;

        double t = Math.max(0.0, Math.min(1.0, ap.dot(ab) / abLenSq));
        Vec3 projection = a.add(ab.scale(t));
        return projection.distanceTo(p) <= threshold;
    }
}
