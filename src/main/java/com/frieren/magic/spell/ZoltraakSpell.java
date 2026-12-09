package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.entity.ZoltraakProjectileEntity;
import com.frieren.magic.item.FernStaffItem;
import com.frieren.magic.item.StaffItem;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ZoltraakSpell implements Spell {

    private static final Map<UUID, String> VARIANT_OVERRIDE = new ConcurrentHashMap<>();

    public static void setVariantOverride(UUID playerId, String variant) {
        if ("auto".equals(variant)) {
            VARIANT_OVERRIDE.remove(playerId);
        } else {
            VARIANT_OVERRIDE.put(playerId, variant);
        }
    }

    public static String getActiveVariant(ServerPlayer player) {
        String override = VARIANT_OVERRIDE.get(player.getUUID());
        if (override != null) return override;
        int mastery = player.getData(ModAttachments.PROFILE).getSpellMasteryLevel("zoltraak");
        if (mastery >= 3) return "large";
        if (mastery >= 2) return "rapid";
        return "single";
    }

    @Override
    public boolean isSustained() {
        return true;
    }

    @Override
    public float getManaCostPerTick() {
        return 1.15f;
    }

    @Override
    public void tickSustained(ServerPlayer player, Level level, int activeTicks) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        String variant = getActiveVariant(player);
        if (activeTicks == 0 || activeTicks % 8 == 0) {
            ModNetworking.syncSustainedCast(player, "zoltraak_" + variant, true);
        }

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        if ("rapid".equals(variant)) {
            // Variant 2: Rapid Fire — 6-10 magic circles distributed in a dome/sphere around the caster
            if (activeTicks % 3 == 0) {
                int circleCount = Math.max(3, com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_CIRCLE_COUNT.get());
                int slot = (activeTicks / 3) % circleCount;
                double rapidRange = com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_RANGE.get();
                float rapidDmg = com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_DAMAGE.get().floatValue();

                Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                Vec3 right = look.cross(worldUp).normalize();
                Vec3 up = right.cross(look).normalize();

                // Distribución esférica en cúpula alrededor del lanzador (espaciado áureo + elevación)
                double frac = (slot + 0.5) / circleCount;
                double azimuth = (slot * 2.399963) + (activeTicks * 0.05);
                double elevation = Math.toRadians(-10.0 + frac * 68.0);
                double domeRadius = 2.0 + (slot % 3) * 0.45;

                Vec3 radialHoriz = look.scale(Math.cos(azimuth)).add(right.scale(Math.sin(azimuth)));
                Vec3 sphereOffset = radialHoriz.scale(Math.cos(elevation) * domeRadius)
                        .add(0.0, Math.sin(elevation) * domeRadius + 0.25, 0.0);
                Vec3 muzzle = eyePos.add(sphereOffset);

                // Todos los disparos de Rapid van paralelos en la dirección exacta a la que apunta el jugador
                Vec3 shotDir = look;

                ZoltraakProjectileEntity proj = new ZoltraakProjectileEntity(level, player, rapidDmg, false);
                proj.setRapid(true);
                proj.setPos(muzzle.x, muzzle.y, muzzle.z);
                float speed = 2.4f * StaffItem.getHeldProjectileVelocityModifier(player);
                proj.shoot(shotDir.x, shotDir.y, shotDir.z, speed, 0.01f);
                level.addFreshEntity(proj);

                // Círculo mágico pequeño (~0.5 bloques de diámetro) en la cúpula con aparición escalonada
                ModNetworking.sendSpellVfx(serverLevel, "zoltraak_rapid_circle", muzzle, muzzle.add(shotDir), 0.25f, 14);

                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.85f, 1.85f);
            }
            return;
        }

        boolean isLarge = "large".equals(variant);
        Vec3 start;
        if (isLarge) {
            start = eyePos.add(look.scale(2.5));
        } else {
            Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = look.cross(worldUp).normalize();
            Vec3 up = right.cross(look).normalize();
            double handSign = (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
            start = eyePos.add(look.scale(1.15)).add(right.scale(handSign * 0.36)).add(up.scale(-0.18));
        }
        double maxRange = isLarge
                ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RANGE.get()
                : com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_RANGE.get();
        Vec3 reach = eyePos.add(look.scale(maxRange));

        BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 end = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;

        if (activeTicks == 0) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, isLarge ? 2.4f : 1.3f, isLarge ? 0.95f : 1.45f);
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.8f, isLarge ? 1.2f : 1.9f);
        } else if (activeTicks % 8 == 0) {
            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.1f, isLarge ? 1.1f : 1.8f);
        }

        // Continuous beam damage every 2 ticks
        if (activeTicks % 2 == 0) {
            var profile = player.getData(ModAttachments.PROFILE);
            int mastery = profile.getSpellMasteryLevel("zoltraak");
            float baseTickDmg = isLarge
                    ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_TICK_DAMAGE.get().floatValue()
                    : com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_TICK_DAMAGE.get().floatValue();
            float tickDamage = baseTickDmg + (mastery - 1) * 1.8f;
            double hitRadius = isLarge
                    ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_HIT_RADIUS.get()
                    : 1.25;
            double knockback = isLarge ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_KNOCKBACK.get() : 0.25;

            AABB beamBox = new AABB(start, end).inflate(hitRadius + 0.5);
            List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, beamBox,
                    e -> e != player && e.isAlive() && distanceToSegment(e.getBoundingBox().getCenter(), start, end) <= hitRadius);
            for (LivingEntity target : targets) {
                DefensiveBarrierSpell.notifyBarrierSpellHit(serverLevel, target, isLarge ? "zoltraak_large" : "zoltraak_single", look);
                MagicPractice.hit(player, target, serverLevel.damageSources().magic(), tickDamage);
                target.invulnerableTime = 0;
                if (knockback > 0.01) {
                    Vec3 push = look.scale(knockback * 0.35).add(0, knockback * 0.08, 0);
                    target.push(push.x, push.y, push.z);
                    target.hurtMarked = true;
                }
            }
        }

        if (isLarge && activeTicks % 4 == 0 && hit.getType() != HitResult.Type.MISS) {
            ModNetworking.sendSpellVfx(serverLevel, "zoltraak_large_sparks", end, end, 1.4f, 8);
            serverLevel.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                            ParticleTypes.BLOCK, level.getBlockState(hit.getBlockPos())),
                    end.x, end.y, end.z, 6, 0.5, 0.5, 0.5, 0.15);
        }
        serverLevel.sendParticles(isLarge ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK,
                end.x, end.y, end.z, isLarge ? 8 : 4, 0.45, 0.45, 0.45, 0.08);
    }

    private static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSq = ab.lengthSqr();
        if (lenSq < 1e-6) return p.distanceTo(a);
        double t = Math.max(0.0, Math.min(1.0, p.subtract(a).dot(ab) / lenSq));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    @Override
    public String getId() {
        return "zoltraak";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.zoltraak");
    }

    @Override
    public float getManaCost() {
        return 15.0f;
    }

    @Override
    public int getMinChargeTicks() {
        return 3;
    }

    @Override
    public int getMaxChargeTicks() {
        return 40;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        String variant = getActiveVariant(player);
        float chargeRatio = Math.min(1.0f, (float) chargeTicks / getMaxChargeTicks());
        float velocityModifier = StaffItem.getHeldProjectileVelocityModifier(player);
        boolean isFernStaff = StaffItem.getHeldStaff(player) instanceof FernStaffItem;
        float inaccuracy = isFernStaff ? 0.02f : 0.08f;

        if ("large".equals(variant)) {
            // Variant 3: Large Zoltraak (giant black trumpet cannon + knockback)
            float damage = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_BURST_DAMAGE.get().floatValue() + (chargeRatio * 25.0f);
            double maxRange = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RANGE.get();
            double hitRadius = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_HIT_RADIUS.get();
            double knockback = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_KNOCKBACK.get();

            Vec3 eyePos = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            Vec3 start = eyePos.add(look.scale(2.5));
            Vec3 reach = eyePos.add(look.scale(maxRange));
            BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 end = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;

            if (level instanceof ServerLevel sl) {
                AABB beamBox = new AABB(start, end).inflate(hitRadius + 0.5);
                List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, beamBox,
                        e -> e != player && e.isAlive() && distanceToSegment(e.getBoundingBox().getCenter(), start, end) <= hitRadius);
                for (LivingEntity target : targets) {
                    DefensiveBarrierSpell.notifyBarrierSpellHit(sl, target, "zoltraak_large", look);
                    MagicPractice.hit(player, target, sl.damageSources().magic(), damage);
                    target.invulnerableTime = 0;
                    if (knockback > 0.01) {
                        Vec3 push = look.scale(knockback).add(0, knockback * 0.15, 0);
                        target.push(push.x, push.y, push.z);
                        target.hurtMarked = true;
                    }
                }
                ModNetworking.sendSpellVfx(sl, "zoltraak_large", start, end, 2.2f, 22);
                ModNetworking.sendSpellVfx(sl, "zoltraak_large_sparks", end, end, 1.8f, 10);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.2f, 0.95f);
        } else if ("rapid".equals(variant)) {
            // Variant 2: Rapid Fire volley (3 fast homing projectiles)
            float damage = com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_DAMAGE.get().floatValue() + (chargeRatio * 10.0f);
            float speed = 2.4f * velocityModifier;
            Vec3 look = player.getLookAngle();
            for (int i = -1; i <= 1; i++) {
                ZoltraakProjectileEntity projectile = new ZoltraakProjectileEntity(level, player, damage, false);
                projectile.setRapid(true);
                double spread = i * 0.08;
                projectile.shoot(look.x + spread, look.y, look.z - spread, speed, inaccuracy);
                level.addFreshEntity(projectile);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5f, 1.8f);
        } else {
            // Variant 1: Single Shot
            float damage = com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_BURST_DAMAGE.get().floatValue() + (chargeRatio * 16.0f);
            float speed = (2.0f + (chargeRatio * 1.4f)) * velocityModifier;
            ZoltraakProjectileEntity projectile = new ZoltraakProjectileEntity(level, player, damage, chargeRatio >= 0.8f);
            Vec3 look = player.getLookAngle();
            projectile.shoot(look.x, look.y, look.z, speed, inaccuracy);
            level.addFreshEntity(projectile);

            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.8f + (chargeRatio * 0.4f));
        }
    }
}
