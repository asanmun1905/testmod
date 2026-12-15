package com.frieren.magic.spell;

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

    public static void cycleVariant(ServerPlayer player) {
        int mastery = player.getData(ModAttachments.PROFILE).getSpellMasteryLevel("zoltraak");
        if (mastery < 2 && !VARIANT_OVERRIDE.containsKey(player.getUUID())) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "§bZoltraak §7· Rapid requiere maestría 2"), true);
            return;
        }
        String next = switch (getActiveVariant(player)) {
            case "single" -> mastery >= 2 ? "rapid" : "single";
            case "rapid" -> mastery >= 3 ? "large" : "single";
            default -> "single";
        };
        VARIANT_OVERRIDE.remove(player.getUUID());
        player.getData(ModAttachments.PROFILE).setSpellVariant("zoltraak", switch (next) {
            case "large" -> 3;
            case "rapid" -> 2;
            default -> 1;
        });
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "§bZoltraak §7· §f" + next.toUpperCase(java.util.Locale.ROOT)), true);
    }

    public static String getActiveVariant(ServerPlayer player) {
        String override = VARIANT_OVERRIDE.get(player.getUUID());
        if (override != null) return override;
        int mastery = player.getData(ModAttachments.PROFILE).getSpellMasteryLevel("zoltraak");
        int selected = player.getData(ModAttachments.PROFILE).getSpellVariant("zoltraak");
        if (selected > 0) mastery = Math.min(mastery, selected);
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
        var cast = player.getData(ModAttachments.MAGIC_SESSION).staff;
        if (cast != null) {
            if (!variant.equals(cast.beamVariant)) {
                cast.beamVariant = variant;
                cast.variantStartedAt = activeTicks;
            }
            activeTicks -= cast.variantStartedAt;
        }
        if (activeTicks % 8 == 0) {
            ModNetworking.syncSustainedCast(player, "zoltraak_" + variant, true);
        }

        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        if ("rapid".equals(variant)) {
            // One seal opens every three ticks across the forward arc.
            if (activeTicks % 3 == 0) {
                int circleCount = Math.max(3, com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_CIRCLE_COUNT.get());
                int slot = (activeTicks / 3) % circleCount;
                float rapidDmg = com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_DAMAGE.get().floatValue();

                Vec3 muzzle = rapidOrigin(player, look, slot, circleCount);
                if (muzzle == null) return;

                // Todos los disparos de Rapid van paralelos en la dirección exacta a la que apunta el jugador
                Vec3 shotDir = look;

                ZoltraakProjectileEntity proj = new ZoltraakProjectileEntity(level, player, rapidDmg, false);
                proj.setRapid(true);
                proj.setPos(muzzle.x, muzzle.y, muzzle.z);
                float speed = 2.4f * StaffItem.getHeldProjectileVelocityModifier(player);
                proj.shoot(shotDir.x, shotDir.y, shotDir.z, speed, 0.01f);
                level.addFreshEntity(proj);

                // El sello central es mayor que los laterales.
                ModNetworking.sendSpellVfx(serverLevel, "zoltraak_rapid_circle", muzzle, muzzle.add(shotDir), slot == 0 ? 0.46f : 0.32f, 14);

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
            start = eyePos.add(look.scale(1.45)).add(right.scale(handSign * 0.28)).add(up.scale(-0.14));
        }
        double maxRange = isLarge
                ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RANGE.get()
                : com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_RANGE.get();
        BeamPath path = beamPath(player, eyePos, start, look, maxRange, 1, isLarge);
        BlockHitResult hit = path.block();
        Vec3 limit = path.end();
        int firstTick = isLarge ? (int) Math.ceil(20 * com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_CHARGE_SEC.get()) : 0;
        if (limit.subtract(start).dot(look) <= 0) {
            if (path.shield() != null && activeTicks >= firstTick + (isLarge ? 0 : 3)
                    && (activeTicks - firstTick) % 2 == 0) {
                DefensiveBarrierSpell.absorb(serverLevel, path.shield(), isLarge ? "zoltraak_large" : "zoltraak_single",
                        sustainedDamage(player, isLarge) * .2f);
            }
            return;
        }
        double distance = start.distanceTo(limit);
        double length = isLarge ? BeamTiming.length(distance, activeTicks / 20.0,
                com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_CHARGE_SEC.get(),
                com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_EXPAND_SPEED.get()) : BeamTiming.front(distance, activeTicks, BeamTiming.SINGLE);
        if (isLarge && length <= 0) return;
        Vec3 end = start.lerp(limit, length / distance);
        activeTicks -= firstTick;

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
        if (length > 0 && activeTicks % 2 == 0) {
            float tickDamage = sustainedDamage(player, isLarge);
            Vec3 farEnd = isLarge && path.shield() != null ? start.add(look.scale(BeamTiming.length(
                    start.distanceTo(hit.getLocation()), (activeTicks + firstTick) / 20.0,
                    com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_CHARGE_SEC.get(),
                    com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_EXPAND_SPEED.get()))) : end;
            double hitRadius = isLarge
                    ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_HIT_RADIUS.get()
                    : 1.25;
            double knockback = isLarge ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_KNOCKBACK.get() : 0.25;

            AABB beamBox = new AABB(start, farEnd).inflate(hitRadius + 0.5);
            List<LivingEntity> targets = serverLevel.getEntitiesOfClass(LivingEntity.class, beamBox,
                    e -> e != player && e.isAlive()
                            && (isLarge || path.shield() == null || path.shield().inFront(e.getBoundingBox().getCenter()))
                            && e.getBoundingBox().getCenter().subtract(farEnd).dot(look) <= 0
                            && distanceToSegment(e.getBoundingBox().getCenter(), start, farEnd) <= hitRadius);
            for (LivingEntity target : targets) {
                float exposure = isLarge && path.shield() != null
                        ? BarrierPlane.exposure(player, target, start, look, hitRadius, 0) : 1;
                if (exposure <= 0) continue;
                com.frieren.magic.spell.DefensiveBarrierSpell.tracedHit(player, target, serverLevel.damageSources().magic(), tickDamage * exposure);
                target.invulnerableTime = 0;
                if (knockback > 0.01) {
                    Vec3 push = look.scale(knockback * 0.35).add(0, knockback * 0.08, 0);
                    target.push(push.x * exposure, push.y * exposure, push.z * exposure);
                    target.hurtMarked = true;
                }
            }
            if (path.shield() != null && length >= distance) {
                DefensiveBarrierSpell.absorb(serverLevel, path.shield(), isLarge ? "zoltraak_large" : "zoltraak_single",
                        tickDamage * .2f);
            }
        }

        if (isLarge && path.shield() == null && length >= distance && activeTicks % 4 == 0 && hit.getType() != HitResult.Type.MISS) {
            ModNetworking.sendSpellVfx(serverLevel, "zoltraak_large_sparks", end, end, 1.4f, 8);
        }
        if (!isLarge) serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                end.x, end.y, end.z, 4, 0.45, 0.45, 0.45, 0.08);
    }

    private static float sustainedDamage(ServerPlayer player, boolean large) {
        int mastery = player.getData(ModAttachments.PROFILE).getSpellMasteryLevel("zoltraak");
        float baseDamage = (large ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_TICK_DAMAGE
                : com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_TICK_DAMAGE).get().floatValue();
        return baseDamage + (mastery - 1) * 1.8f;
    }

    /** Alternating lateral seals stay in front even when aiming vertically. */
    @javax.annotation.Nullable
    public static Vec3 rapidOrigin(LivingEntity caster, Vec3 look, int slot, int count) {
        Vec3 eye = caster.getEyePosition();
        Vec3 right = look.cross(Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(look).normalize();
        int pair = (slot + 1) / 2;
        double fraction = pair / (double) Math.max(1, count / 2);
        double lateral = slot == 0 ? 0 : (slot % 2 == 1 ? 1 : -1) * (0.65 + 1.05 * fraction);
        double height = slot == 0 ? 0 : 0.24 + 0.95 * Math.cos(pair * 2.4);
        Vec3 origin = eye.add(look.scale(2.15 - fraction * 0.55)).add(right.scale(lateral)).add(up.scale(height));
        Vec3 offset = origin.subtract(eye);
        BlockHitResult block = trace(caster, eye, offset.normalize(), offset.length());
        var contact = BarrierPlane.first(caster.level(), caster, eye, block.getLocation(), 1);
        if (contact != null) {
            if (caster.level() instanceof ServerLevel server) {
                DefensiveBarrierSpell.absorb(server, contact, "zoltraak_rapid",
                        DefensiveBarrierSpell.PROJECTILE_BLOCK_MANA_COST);
            }
            return null;
        }
        return block.getType() == HitResult.Type.MISS ? origin : null;
    }

    public record BeamPath(BlockHitResult block, BarrierPlane.Contact shield) {
        public Vec3 end() {
            return shield == null ? block.getLocation() : shield.axisPoint();
        }
    }

    public static BeamPath beamPath(LivingEntity caster, Vec3 eye, Vec3 muzzle, Vec3 look, double range, float tick, boolean large) {
        BlockHitResult block = trace(caster, eye, look, range);
        var contact = BarrierPlane.firstFromMuzzle(caster, eye, muzzle, block.getLocation(), look, tick,
                large ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_HIT_RADIUS.get() : 0);
        return new BeamPath(block, contact);
    }

    public static BlockHitResult trace(LivingEntity caster, Vec3 eye, Vec3 look, double range) {
        return caster.level().clip(new ClipContext(eye, eye.add(look.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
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
            BeamPath path = beamPath(player, eyePos, start, look, maxRange, 1, true);
            Vec3 end = path.end();
            if (path.shield() == null && end.subtract(start).dot(look) <= 0) return;

            if (level instanceof ServerLevel sl) {
                Vec3 visualStart = end.subtract(start).dot(look) > 0 ? start : eyePos;
                Vec3 visualEnd = path.block().getLocation();
                if (visualEnd.subtract(visualStart).dot(look) <= 0) visualEnd = end;
                ModNetworking.sendSpellVfx(sl, "zoltraak_large", visualStart, visualEnd, 2.2f, 22);
                BeamArrival.schedule(player, () -> {
                    BeamPath arrival = beamPath(player, eyePos, start, look, maxRange, 1, true);
                    var contact = arrival.shield();
                    if (arrival.end().subtract(start).dot(look) <= 0) {
                        if (contact != null) DefensiveBarrierSpell.absorb(sl, contact, "zoltraak_large", damage * .2f);
                        return;
                    }
                    Vec3 impactEnd = arrival.block().getLocation();
                    AABB beamBox = new AABB(start, impactEnd).inflate(hitRadius + 0.5);
                    List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, beamBox,
                            e -> e != player && e.isAlive()
                                && e.getBoundingBox().getCenter().subtract(impactEnd).dot(look) <= 0
                                && distanceToSegment(e.getBoundingBox().getCenter(), start, impactEnd) <= hitRadius);
                    for (LivingEntity target : targets) {
                        float exposure = contact == null ? 1 : BarrierPlane.exposure(player, target, start, look, hitRadius, 0);
                        if (exposure <= 0) continue;
                        com.frieren.magic.spell.DefensiveBarrierSpell.tracedHit(player, target, sl.damageSources().magic(), damage * exposure);
                        target.invulnerableTime = 0;
                        if (knockback > 0.01) {
                            Vec3 push = look.scale(knockback).add(0, knockback * 0.15, 0);
                            target.push(push.x * exposure, push.y * exposure, push.z * exposure);
                            target.hurtMarked = true;
                        }
                    }
                    if (contact != null) DefensiveBarrierSpell.absorb(sl, contact, "zoltraak_large", damage * .2f);
                    if (contact == null && arrival.block().getType() != HitResult.Type.MISS) {
                        ModNetworking.sendSpellVfx(sl, "zoltraak_large_sparks", impactEnd, impactEnd, 1.8f, 10);
                    }
                });
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.2f, 0.95f);
        } else if ("rapid".equals(variant)) {
            // Variant 2: three-shot volley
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
