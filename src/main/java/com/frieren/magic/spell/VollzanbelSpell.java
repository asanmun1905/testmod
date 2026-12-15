package com.frieren.magic.spell;

import com.frieren.magic.ModConfig;
import com.frieren.magic.network.ModNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Vollzanbel (Llamarada Infernal): Muro masivo y continuo de fuego carmesí oscuro.
 * No lanza proyectiles: desata un torrente de llamas infernales en cono frente al mago.
 */
public class VollzanbelSpell implements Spell {

    @Override
    public boolean isSustained() {
        return true;
    }

    @Override
    public float getManaCostPerTick() {
        return 1.65f;
    }

    @Override
    public void tickSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        if (activeTicks == 0 || activeTicks % 8 == 0) {
            ModNetworking.syncSustainedCast(player, "vollzanbel", true);
        }

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();
        double handSign = (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;

        double range = ModConfig.VOLLZANBEL_RANGE.get();
        float focusRadius = ModConfig.VOLLZANBEL_FOCUS_RADIUS.get().floatValue();
        double halfAngleRad = Math.toRadians(ModConfig.VOLLZANBEL_CONE_HALF_ANGLE.get());
        double tanHalfAngle = Math.tan(halfAngleRad);
        double pulseFreq = ModConfig.VOLLZANBEL_PULSE_FREQUENCY_HZ.get();
        float tickDamage = ModConfig.VOLLZANBEL_TICK_DAMAGE.get().floatValue();

        Vec3 start = eyePos.add(look.scale(1.65)).add(right.scale(handSign * 0.34)).add(up.scale(-0.14));
        Vec3 reach = start.add(look.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(start, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;
        double actualLen = start.distanceTo(end);

        // Recortar también al primer mob en la línea central si está antes del bloque
        AABB rayBox = new AABB(start, end).inflate(0.5);
        for (LivingEntity cand : serverLevel.getEntitiesOfClass(LivingEntity.class, rayBox,
                e -> e != player && e.isAlive())) {
            var optHit = cand.getBoundingBox().inflate(0.2).clip(start, end);
            if (optHit.isPresent()) {
                double d = start.distanceTo(optHit.get());
                if (d < actualLen) {
                    actualLen = d;
                    end = optHit.get();
                }
            }
        }
        BlockHitResult muzzleBlock = level.clip(new ClipContext(eyePos, start, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        var shield = BarrierPlane.firstFromMuzzle(player, eyePos, start,
                muzzleBlock.getType() == HitResult.Type.MISS ? end : muzzleBlock.getLocation(), look, 1, 0);
        if (shield != null && shield.point().subtract(start).dot(look) <= 0) {
            if (activeTicks >= 3 && activeTicks % 2 == 0) {
                DefensiveBarrierSpell.absorb(serverLevel, shield, "vollzanbel", 1.5f);
            }
            return;
        }
        if (muzzleBlock.getType() != HitResult.Type.MISS) return;
        if (shield != null) actualLen = start.distanceTo(shield.point());
        final double finalLen = BeamTiming.front(actualLen, activeTicks, BeamTiming.FIRE);
        boolean arrived = finalLen >= actualLen;
        end = start.add(look.scale(finalLen));
        float maxConeR = (float) (focusRadius + finalLen * tanHalfAngle);

        if (activeTicks == 0) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.8f, 0.45f);
        } else if (activeTicks % 4 == 0) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.3f, 0.55f);
        }

        // Daño en cono matemático real sincronizado con el cono visual y modulado por el pulso (más frecuente en el pico)
        double pulseWave = 0.5 + 0.5 * Math.sin((activeTicks / 20.0) * Math.PI * 2.0 * pulseFreq + 0.25 * Math.sin((activeTicks / 20.0) * 1.7));
        int damageCadence = pulseWave > 0.70 ? 1 : 2;
        if (activeTicks % damageCadence == 0 && finalLen > 0.1) {
            float pulsedDmg = tickDamage * (float) (0.55 + 0.90 * pulseWave);

            AABB coneBox = new AABB(start, end).inflate(maxConeR + 0.75);
            List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, coneBox,
                    e -> {
                        if (e == player || !e.isAlive() || (shield != null && !shield.inFront(e.getBoundingBox().getCenter()))) return false;
                        Vec3 toTarget = e.getBoundingBox().getCenter().subtract(start);
                        double proj = toTarget.dot(look);
                        if (proj < -0.25 || proj > finalLen + 0.4) return false;
                        double clampedProj = Math.max(0.0, proj);
                        double allowedR = focusRadius + clampedProj * tanHalfAngle + e.getBbWidth() * 0.45;
                        double perpDist = toTarget.subtract(look.scale(proj)).length();
                        return perpDist <= allowedR;
                    });
            for (LivingEntity target : targets) {
                target.setRemainingFireTicks(160);
                DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().inFire(), pulsedDmg);
                target.invulnerableTime = 0;
            }
            if (arrived && shield != null) DefensiveBarrierSpell.absorb(serverLevel, shield, "vollzanbel", 1.5f);
            if (arrived && shield == null && hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceToSqr(end) < .001
                    && ModConfig.VOLLZANBEL_ALLOW_BLOCK_MELTING.get()
                    && serverLevel.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
                BlockPos hitPos = hit.getBlockPos().relative(hit.getDirection());
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos firePos = hitPos.offset(dx, 0, dz);
                        if (serverLevel.isEmptyBlock(firePos) && !serverLevel.isEmptyBlock(firePos.below())) {
                            serverLevel.setBlockAndUpdate(firePos, Blocks.FIRE.defaultBlockState());
                        }
                    }
                }
            }
        }

        if (arrived && actualLen < range && shield == null && activeTicks % 6 == 0) {
            ModNetworking.sendSpellVfx(serverLevel, "vollzanbel_impact", start, end, maxConeR, 14);
        }
        if (arrived && actualLen < range && shield == null && actualLen > 1 && activeTicks % 4 == 0) {
            serverLevel.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 2, 0.18, 0.12, 0.18, 0.02);
        }
    }

    @Override
    public String getId() {
        return "vollzanbel";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.vollzanbel");
    }

    @Override
    public float getManaCost() {
        return 35.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 4;
    }

    @Override
    public int getMaxChargeTicks() {
        return 50;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 start = eyePos.add(look.scale(1.8));
        double range = ModConfig.VOLLZANBEL_RANGE.get();
        float coneRadius = ModConfig.VOLLZANBEL_CONE_RADIUS.get().floatValue();
        Vec3 reach = eyePos.add(look.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;

        float chargeRatio = Math.min(1.0f, (float) chargeTicks / getMaxChargeTicks());
        float damage = ModConfig.VOLLZANBEL_BURST_DAMAGE.get().floatValue() + chargeRatio * 20.0f;

        var shield = BarrierPlane.firstFromMuzzle(player, eyePos, start, end, look, 1, 0);
        Vec3 limit = shield == null ? end : shield.point();
        Vec3 visualStart = limit.subtract(start).dot(look) > 0 ? start : eyePos;
        ModNetworking.sendSpellVfx(serverLevel, "vollzanbel", visualStart, limit, coneRadius, 10);
        BeamArrival.schedule(player, () -> {
            Vec3 arrivalEnd = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player)).getLocation();
            var contact = BarrierPlane.firstFromMuzzle(player, eyePos, start, arrivalEnd, look, 1, 0);
            if (contact != null) DefensiveBarrierSpell.absorb(serverLevel, contact, "vollzanbel", 7);
            else if (arrivalEnd.subtract(start).dot(look) > 0) impact(player, serverLevel, start, arrivalEnd, coneRadius, damage);
        });
    }

    private void impact(ServerPlayer player, ServerLevel serverLevel, Vec3 start, Vec3 end, float coneRadius, float damage) {
        AABB coneBox = new AABB(start, end).inflate(coneRadius);
        List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, coneBox,
                e -> e != player && e.isAlive());
        for (LivingEntity target : targets) {
            target.setRemainingFireTicks(180);
            com.frieren.magic.spell.DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().inFire(), damage);
        }

        ModNetworking.sendSpellVfx(serverLevel, "vollzanbel_impact", start, end, coneRadius, 22);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 2.0f, 0.45f);
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.8f, 0.6f);
    }
}
