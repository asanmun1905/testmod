package com.frieren.magic.aondor;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.network.SyncAonEffectPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Ejecutor en servidor de los Aones con efecto documentado (Fase D, E, F y G: combinaciones y modificadores).
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public final class AonEffectExecutor {

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final List<ActiveAonEffect> ACTIVE = new CopyOnWriteArrayList<>();

    private AonEffectExecutor() {}

    public static void execute(ServerPlayer caster, ServerLevel level, AonPlane plane,
                               AonRecognizer.RecognitionResult res, boolean partial) {
        execute(caster, level, plane, res, partial, 2.0f, List.of());
    }

    public static void execute(ServerPlayer caster, ServerLevel level, AonPlane plane,
                               AonRecognizer.RecognitionResult res, boolean partial, float avgWidthLevel) {
        execute(caster, level, plane, res, partial, avgWidthLevel, List.of());
    }

    public static void execute(ServerPlayer caster, ServerLevel level, AonPlane plane,
                               AonRecognizer.RecognitionResult res, boolean partial,
                               float avgWidthLevel, List<String> modifiers) {
        AonTemplate tpl = res.template();
        if (tpl == null) return;

        // AonDor no consume maná: se alimenta directamente del Dor del terreno y escala con tamaño, grosor y modificadores
        float modSizeMul = 1.0f;
        float modPowerMul = 1.0f;
        if (modifiers != null && !modifiers.isEmpty()) {
            for (String m : modifiers) {
                if ("rao".equals(m) || "aon".equals(m)) {
                    modPowerMul *= 1.50f;
                    modSizeMul *= 1.35f;
                } else {
                    modPowerMul *= 1.15f;
                }
            }
        }

        float sizeScale = Mth.clamp((res.sizeBlocks() / 1.4f) * modSizeMul, 0.55f, 2.8f);
        float widthMul = 0.85f + 0.08f * Mth.clamp(avgWidthLevel, 1.0f, 5.0f);

        float rotRad = (float) Math.toRadians(res.rotationDeg());
        Vec3 outward = getOutwardDir(plane);
        float powerMul = (partial ? 0.38f : 1.0f) * widthMul * modPowerMul;

        String effKey = (tpl.effect() != null && !tpl.effect().isEmpty()) ? tpl.effect() : tpl.id();
        switch (effKey) {
            case "fire_column", "ehe" -> executeEhe(caster, level, plane, sizeScale, rotRad, partial, powerMul);
            case "light_burst", "daa" -> executeDaa(caster, level, plane, outward, sizeScale, partial, powerMul);
            case "light_wall", "edo" -> executeEdo(caster, level, plane, sizeScale, partial);
            case "cool_light", "ashe" -> executeAshe(caster, level, plane, sizeScale, partial);
            case "teleport", "tia" -> executeTia(caster, level, plane, outward, sizeScale, partial);
            case "heal", "ien" -> executeIen(caster, level, plane, sizeScale, partial, powerMul);
            case "amplify" -> executeAmplify(caster, level, plane, sizeScale, partial);
            case "calm_link" -> executeCalmLink(caster, level, plane, sizeScale, partial);
            case "dor_pulse" -> executeDorPulse(caster, level, plane, outward, sizeScale, partial, powerMul);
            case "growth" -> executeGrowth(caster, level, plane, sizeScale, partial);
            case "illusion" -> executeIllusion(caster, level, plane, sizeScale, partial);
            case "life_bloom" -> executeLifeBloom(caster, level, plane, sizeScale, partial, powerMul);
            case "link_timing" -> executeLinkTiming(caster, level, plane, sizeScale, partial);
            case "ore_sense" -> executeOreSense(caster, level, plane, sizeScale, partial);
            case "water_surge" -> executeWaterSurge(caster, level, plane, outward, sizeScale, partial, powerMul);
            default -> executeMinorAura(caster, level, plane, tpl, sizeScale, partial);
        }

        if (!partial && modifiers != null && !modifiers.isEmpty()) {
            applyModifierSynergies(caster, level, plane, sizeScale, powerMul, modifiers);
        }
    }

    private static void applyModifierSynergies(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                               float sizeScale, float powerMul, List<String> modifiers) {
        double r = 4.5 * sizeScale;
        AABB box = AABB.ofSize(plane.origin(), r * 2, r * 2, r * 2);
        for (String mod : modifiers) {
            switch (mod) {
                case "ien", "mea" -> {
                    caster.heal(5.0f * powerMul);
                    caster.removeEffect(MobEffects.POISON);
                    caster.removeEffect(MobEffects.WITHER);
                    caster.removeEffect(MobEffects.WEAKNESS);
                    for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, box,
                            e -> e.isAlive() && (e instanceof ServerPlayer || e instanceof net.minecraft.world.entity.animal.Animal))) {
                        ally.heal(4.0f * powerMul);
                    }
                }
                case "shao" -> {
                    int dur = (int) (140 * Math.min(2.0f, powerMul));
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.INVISIBILITY, dur, 0));
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1));
                }
                case "ene" -> {
                    int dur = (int) (180 * Math.min(2.0f, powerMul));
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DIG_SPEED, dur, 1));
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1));
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.JUMP, dur, 0));
                }
                case "ehe" -> {
                    for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, box,
                            e -> e.isAlive() && e != caster)) {
                        enemy.igniteForSeconds(5.0f);
                        enemy.hurt(level.damageSources().inFire(), 4.0f * powerMul);
                    }
                }
                case "eno" -> {
                    caster.clearFire();
                    for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, box,
                            e -> e.isAlive() && e != caster)) {
                        enemy.clearFire();
                        enemy.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                    }
                }
                case "edo" -> {
                    int dur = (int) (160 * Math.min(2.0f, powerMul));
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, dur, 0));
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.ABSORPTION, dur, 1));
                }
                case "ashe" -> {
                    for (LivingEntity enemy : level.getEntitiesOfClass(LivingEntity.class, box,
                            e -> e.isAlive() && e != caster)) {
                        enemy.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.GLOWING, 160, 0));
                    }
                }
                case "dii" -> {
                    caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.REGENERATION, 120, 1));
                }
                default -> {
                    // Bono de resonancia ya aplicado a modPowerMul
                }
            }
        }
    }

    private static Vec3 getOutwardDir(AonPlane plane) {
        return plane.onBlock() ? plane.normal().normalize() : plane.normal().scale(-1.0).normalize();
    }

    // ─── EHE: Columna de fuego (tamaño = diámetro, orientación = dirección; en suelo apunta arriba) ───
    private static void executeEhe(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                   float sizeScale, float rotRad, boolean partial, float powerMul) {
        Vec3 dir;
        if (plane.onBlock() && plane.normal().y > 0.7) {
            dir = new Vec3(0, 1, 0);
        } else {
            Vec3 base = getOutwardDir(plane);
            Vec3 tilt = plane.uAxis().scale(Math.cos(rotRad) * 0.42).add(plane.vAxis().scale(Math.sin(rotRad) * 0.42));
            dir = base.add(tilt).normalize();
        }
        float radius = 0.95f * sizeScale * (partial ? 0.65f : 1.0f);
        float length = (partial ? 4.5f : 11.5f) * (0.75f + 0.35f * sizeScale);
        int durTicks = Math.max(20, (int) Math.round(ModConfig.AONDOR_EHE_DURATION_SEC.get() * 20.0 * (partial ? 0.35f : 1.0f)));

        ActiveAonEffect eff = new ActiveAonEffect(NEXT_ID.getAndIncrement(), SyncAonEffectPacket.TYPE_EHE,
                level, caster.getUUID(), plane.origin(), dir, plane.uAxis(), plane.vAxis(),
                radius, length, durTicks, powerMul);
        ACTIVE.add(eff);
        syncEffect(eff, false);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 2.0f, 0.75f);
    }

    // ─── DAA: Ráfaga de luz explosiva ───
    private static void executeDaa(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                   Vec3 outward, float sizeScale, boolean partial, float powerMul) {
        double range = (partial ? 6.0 : 14.0) * (0.8 + 0.3 * sizeScale);
        Vec3 reach = plane.origin().add(outward.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(plane.origin(), reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 impact = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;

        float blastR = (3.5f + sizeScale * 3.0f) * (partial ? 0.55f : 1.0f);
        float dmg = (14.0f + sizeScale * 14.0f) * powerMul;

        AABB box = AABB.ofSize(impact, blastR * 2.0, blastR * 2.0, blastR * 2.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.getUUID().equals(caster.getUUID()))) {
            double d = target.position().distanceTo(impact);
            if (d > blastR) continue;
            float falloff = (float) Math.max(0.25, 1.0 - d / blastR);
            target.invulnerableTime = 0;
            target.hurt(level.damageSources().magic(), dmg * falloff);
            Vec3 away = target.position().subtract(impact);
            if (away.lengthSqr() < 0.01) away = outward;
            target.setDeltaMovement(away.normalize().scale(1.45 * falloff).add(0, 0.45, 0));
            target.hasImpulse = true;
        }

        ModNetworking.sendSpellVfx(level, "aon_daa_burst", plane.origin(), impact, blastR, partial ? 10 : 18);
        level.playSound(null, impact.x, impact.y, impact.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, partial ? 1.4f : 2.6f, 1.25f);
    }

    // ─── EDO: Pared fina de luz que resiste empujes ───
    private static void executeEdo(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                   float sizeScale, boolean partial) {
        float halfW = 1.6f * sizeScale * (partial ? 0.65f : 1.0f);
        float halfH = 1.4f * sizeScale * (partial ? 0.65f : 1.0f);
        int durTicks = Math.max(25, (int) Math.round(ModConfig.AONDOR_EDO_DURATION_SEC.get() * 20.0 * (partial ? 0.35f : 1.0f)));

        ActiveAonEffect eff = new ActiveAonEffect(NEXT_ID.getAndIncrement(), SyncAonEffectPacket.TYPE_EDO,
                level, caster.getUUID(), plane.origin(), plane.normal().normalize(), plane.uAxis(), plane.vAxis(),
                halfW, halfH, durTicks, partial ? 0.4f : 1.0f);
        ACTIVE.add(eff);
        syncEffect(eff, false);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.PLAYERS, 1.8f, 1.2f);
    }

    // ─── ASHE: Luz sin calor ───
    private static void executeAshe(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                    float sizeScale, boolean partial) {
        int durTicks = Math.max(30, (int) Math.round(ModConfig.AONDOR_ASHE_DURATION_SEC.get() * 20.0 * (partial ? 0.30f : 1.0f)));
        BlockPos lightPos = BlockPos.containing(plane.origin());
        BlockPos placedPos = null;
        if (level.isEmptyBlock(lightPos)) {
            int lvl = partial ? 9 : 15;
            level.setBlock(lightPos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lvl), 3);
            placedPos = lightPos.immutable();
        }

        ActiveAonEffect eff = new ActiveAonEffect(NEXT_ID.getAndIncrement(), SyncAonEffectPacket.TYPE_ASHE,
                level, caster.getUUID(), plane.origin(), plane.normal(), plane.uAxis(), plane.vAxis(),
                0.35f * sizeScale, 1.0f, durTicks, partial ? 0.4f : 1.0f);
        eff.lightBlockPos = placedPos;
        ACTIVE.add(eff);
        syncEffect(eff, false);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.65f);
    }

    // ─── TIA: Teletransporte con distancia, dirección, comprobación de destino y riesgo configurable ───
    private static void executeTia(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                   Vec3 outward, float sizeScale, boolean partial) {
        double maxRange = ModConfig.AONDOR_TIA_MAX_RANGE.get();
        double dist = Mth.clamp(sizeScale * 14.0 * (partial ? 0.45 : 1.0), 5.0, maxRange);
        Vec3 start = caster.position();
        Vec3 desired = start.add(outward.scale(dist));

        boolean safeCheck = ModConfig.AONDOR_TIA_SAFE_CHECK.get();
        boolean risk = ModConfig.AONDOR_TIA_RISK_ENABLED.get();
        Vec3 dest = desired;

        if (safeCheck) {
            BlockHitResult hit = level.clip(new ClipContext(caster.getEyePosition(), desired.add(0, 1.0, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            if (hit.getType() != HitResult.Type.MISS) {
                if (risk) {
                    caster.hurt(level.damageSources().inWall(), 4.0f);
                }
                dest = hit.getLocation().subtract(outward.scale(0.85));
            }
            BlockPos bp = BlockPos.containing(dest);
            for (int up = 0; up < 4; up++) {
                BlockPos p = bp.above(up);
                if (!level.getBlockState(p).isSuffocating(level, p)
                        && !level.getBlockState(p.above()).isSuffocating(level, p.above())) {
                    dest = new Vec3(dest.x, p.getY() + 0.05, dest.z);
                    break;
                }
            }
        }

        ModNetworking.sendSpellVfx(level, "aon_tia_trail", start.add(0, 1.0, 0), dest.add(0, 1.0, 0), sizeScale, 16);
        caster.teleportTo(level, dest.x, dest.y, dest.z, caster.getYRot(), caster.getXRot());
        caster.fallDistance = 0.0f;
        level.playSound(null, dest.x, dest.y, dest.z,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.4f, 1.15f);
    }

    // ─── IEN: Curación base ───
    private static void executeIen(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                   float sizeScale, boolean partial, float powerMul) {
        float healAmt = (5.0f + sizeScale * 6.0f) * powerMul;
        double rad = 1.8 + sizeScale * 1.4;
        AABB box = AABB.ofSize(plane.origin(), rad * 2.0, rad * 2.0, rad * 2.0);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive);
        if (!targets.contains(caster)) {
            caster.heal(healAmt);
        }
        for (LivingEntity le : targets) {
            le.heal(healAmt);
            if (!partial && sizeScale >= 1.0f) {
                le.removeEffect(MobEffects.POISON);
                le.removeEffect(MobEffects.WEAKNESS);
                le.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            }
        }
        ModNetworking.sendSpellVfx(level, "aon_ien_heal", plane.origin(), plane.origin().add(0, 2.2, 0), sizeScale, 20);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.3f, 1.45f);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;

        Iterator<ActiveAonEffect> it = ACTIVE.iterator();
        while (it.hasNext()) {
            ActiveAonEffect eff = it.next();
            if (eff.level.getServer().overworld() == null) {
                ACTIVE.remove(eff);
                continue;
            }
            eff.ageTicks++;

            if (eff.effectType == SyncAonEffectPacket.TYPE_EHE) {
                tickEheColumn(eff);
            } else if (eff.effectType == SyncAonEffectPacket.TYPE_EDO) {
                tickEdoWall(eff);
            }

            if (eff.ageTicks % 4 == 0) {
                syncEffect(eff, false);
            }
            if (eff.ageTicks >= eff.durationTicks) {
                if (eff.lightBlockPos != null && eff.level.getBlockState(eff.lightBlockPos).is(Blocks.LIGHT)) {
                    eff.level.setBlock(eff.lightBlockPos, Blocks.AIR.defaultBlockState(), 3);
                }
                syncEffect(eff, true);
                ACTIVE.remove(eff);
            }
        }
    }

    private static void tickEheColumn(ActiveAonEffect eff) {
        if (eff.ageTicks % 3 != 0) return;
        Vec3 start = eff.origin;
        Vec3 end = start.add(eff.dir.scale(eff.sizeB));
        float r = eff.sizeA;
        AABB box = new AABB(start, end).inflate(r + 0.5);
        for (LivingEntity target : eff.level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.getUUID().equals(eff.ownerId))) {
            Vec3 c = target.getBoundingBox().getCenter();
            if (distToSegment(c, start, end) <= r + target.getBbWidth() * 0.4) {
                target.setRemainingFireTicks(100);
                target.invulnerableTime = 0;
                target.hurt(eff.level.damageSources().inFire(), (5.5f + r * 3.0f) * eff.powerMul);
            }
        }
    }

    private static void tickEdoWall(ActiveAonEffect eff) {
        double maxR = Math.max(eff.sizeA, eff.sizeB) + 1.2;
        AABB box = AABB.ofSize(eff.origin, maxR * 2.0, maxR * 2.0, maxR * 2.0);
        for (Entity e : eff.level.getEntities((Entity) null, box, ent -> ent.isAlive() && !ent.getUUID().equals(eff.ownerId))) {
            Vec3 rel = e.position().subtract(eff.origin);
            double distPlane = rel.dot(eff.dir);
            double u = Math.abs(rel.dot(eff.uAxis));
            double v = Math.abs(rel.dot(eff.vAxis));
            if (Math.abs(distPlane) < 0.85 && u <= eff.sizeA + 0.4 && v <= eff.sizeB + 0.4) {
                Vec3 pushDir = eff.dir.scale(distPlane >= 0 ? 1.0 : -1.0);
                if (e instanceof Projectile p) {
                    double spd = Math.max(0.8, p.getDeltaMovement().length());
                    p.setDeltaMovement(pushDir.scale(spd));
                    p.hasImpulse = true;
                    p.hurtMarked = true;
                } else {
                    e.setDeltaMovement(pushDir.scale(0.65).add(0, 0.12, 0));
                    e.hasImpulse = true;
                    e.hurtMarked = true;
                }
            }
        }
    }

    private static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSq = ab.lengthSqr();
        if (lenSq < 1e-6) return p.distanceTo(a);
        double t = Mth.clamp(p.subtract(a).dot(ab) / lenSq, 0.0, 1.0);
        return p.distanceTo(a.add(ab.scale(t)));
    }

    // ─── Fase E: Resto de efectos del índice AonDor ───

    private static void executeAmplify(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                       float sizeScale, boolean partial) {
        int dur = (int) ((partial ? 120 : 320) * (0.8f + 0.35f * sizeScale));
        int amp = partial ? 0 : (sizeScale > 1.35f ? 1 : 0);
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_BOOST, dur, amp));
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.ABSORPTION, dur, amp));
        ModNetworking.sendSpellVfx(level, "aon_daa_burst", plane.origin(), plane.origin().add(0, 0.4, 0), 2.2f * sizeScale, 10);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.35f);
    }

    private static void executeCalmLink(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                        float sizeScale, boolean partial) {
        double r = (partial ? 4.0 : 8.5) * sizeScale;
        AABB box = AABB.ofSize(plane.origin(), r * 2, r * 2, r * 2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (e instanceof net.minecraft.world.entity.Mob mob) {
                mob.setTarget(null);
            }
            if (e instanceof net.minecraft.world.entity.animal.Animal || e instanceof ServerPlayer) {
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.REGENERATION, partial ? 60 : 160, 0));
            }
        }
        ModNetworking.sendSpellVfx(level, "aon_ien_heal", plane.origin(), plane.origin().add(0, 0.8, 0), (float) r, 12);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.3f, 1.15f);
    }

    private static void executeDorPulse(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                        Vec3 outward, float sizeScale, boolean partial, float powerMul) {
        double r = (partial ? 3.5 : 7.0) * sizeScale;
        AABB box = AABB.ofSize(plane.origin(), r * 2, r * 2, r * 2);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box, ent -> ent != caster)) {
            if (e instanceof Projectile) {
                e.discard();
            } else if (e instanceof LivingEntity le && le.isAlive()) {
                Vec3 push = le.position().subtract(plane.origin());
                if (push.lengthSqr() < 0.01) push = outward;
                le.setDeltaMovement(push.normalize().scale(1.25 * powerMul).add(0, 0.35, 0));
                le.hasImpulse = true;
                le.hurt(level.damageSources().magic(), 6.0f * sizeScale * powerMul);
            }
        }
        ModNetworking.sendSpellVfx(level, "aon_daa_burst", plane.origin(), plane.origin().add(outward.scale(1.2)), (float) r, 14);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.8f, 1.55f);
    }

    private static void executeGrowth(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                      float sizeScale, boolean partial) {
        int rad = Mth.clamp((int) Math.round((partial ? 2.0 : 4.5) * sizeScale), 2, 7);
        BlockPos center = BlockPos.containing(plane.origin());
        int grown = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-rad, -2, -rad), center.offset(rad, 2, rad))) {
            BlockState st = level.getBlockState(pos);
            if (st.getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock bm
                    && bm.isValidBonemealTarget(level, pos, st)) {
                bm.performBonemeal(level, level.random, pos, st);
                grown++;
            }
        }
        ModNetworking.sendSpellVfx(level, "aon_ien_heal", plane.origin(), plane.origin().add(0, 0.5, 0), rad, 12);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.BONE_MEAL_USE, SoundSource.PLAYERS, 1.4f, 1.1f);
        caster.displayClientMessage(Component.literal("§a[Aon Dii] Brotes revitalizados: §f" + grown), true);
    }

    private static void executeIllusion(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                        float sizeScale, boolean partial) {
        int dur = (int) ((partial ? 100 : 280) * (0.8f + 0.3f * sizeScale));
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.INVISIBILITY, dur, 0));
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, 1));
        ModNetworking.sendSpellVfx(level, "aon_tia_warp", plane.origin(), caster.position().add(0, 1.0, 0), 1.6f * sizeScale, 12);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.2f, 1.25f);
    }

    private static void executeLifeBloom(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                         float sizeScale, boolean partial, float powerMul) {
        double r = (partial ? 4.0 : 8.0) * sizeScale;
        AABB box = AABB.ofSize(plane.origin(), r * 2, r * 2, r * 2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                ent -> ent.isAlive() && (ent == caster || ent instanceof ServerPlayer || ent instanceof net.minecraft.world.entity.animal.Animal))) {
            e.removeEffect(MobEffects.POISON);
            e.removeEffect(MobEffects.WITHER);
            e.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            e.removeEffect(MobEffects.WEAKNESS);
            e.heal(6.0f * sizeScale * powerMul);
        }
        ModNetworking.sendSpellVfx(level, "aon_ien_heal", plane.origin(), plane.origin().add(0, 1.0, 0), (float) r, 14);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2f, 1.4f);
    }

    private static void executeLinkTiming(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                          float sizeScale, boolean partial) {
        int dur = (int) ((partial ? 120 : 300) * (0.8f + 0.3f * sizeScale));
        int amp = partial ? 0 : 1;
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DIG_SPEED, dur, amp));
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SPEED, dur, amp));
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.JUMP, dur, 0));
        ModNetworking.sendSpellVfx(level, "aon_tia_warp", plane.origin(), plane.origin().add(0, 0.5, 0), 1.4f * sizeScale, 10);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.2f, 1.45f);
    }

    private static void executeOreSense(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                        float sizeScale, boolean partial) {
        int rad = Mth.clamp((int) Math.round((partial ? 5.0 : 10.0) * sizeScale), 4, 14);
        BlockPos center = BlockPos.containing(plane.origin());
        int oreCount = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-rad, -rad, -rad), center.offset(rad, rad, rad))) {
            if (level.getBlockState(pos).is(net.neoforged.neoforge.common.Tags.Blocks.ORES)) {
                oreCount++;
            }
        }
        ModNetworking.sendSpellVfx(level, "aon_daa_burst", plane.origin(), plane.origin().add(0, 0.3, 0), rad * 0.5f, 10);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.PLAYERS, 1.4f, 1.6f);
        caster.displayClientMessage(Component.literal(
                "§6[Aon Rii] §fMenas detectadas en " + rad + "b: §e" + oreCount), true);
    }

    private static void executeWaterSurge(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                          Vec3 outward, float sizeScale, boolean partial, float powerMul) {
        int rad = Mth.clamp((int) Math.round((partial ? 3.0 : 5.5) * sizeScale), 2, 7);
        BlockPos center = BlockPos.containing(plane.origin());
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-rad, -2, -rad), center.offset(rad, 2, rad))) {
            BlockState st = level.getBlockState(pos);
            if (st.is(Blocks.FIRE) || st.is(Blocks.SOUL_FIRE)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            } else if (st.getBlock() instanceof net.minecraft.world.level.block.FarmBlock) {
                level.setBlock(pos, st.setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7), 3);
            }
        }
        AABB box = AABB.ofSize(plane.origin(), rad * 2.0, rad * 2.0, rad * 2.0);
        for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive())) {
            le.clearFire();
            if (le != caster) {
                Vec3 push = le.position().subtract(plane.origin());
                if (push.lengthSqr() < 0.01) push = outward;
                le.setDeltaMovement(push.normalize().scale(1.1 * powerMul).add(0, 0.3, 0));
                le.hasImpulse = true;
            }
        }
        ModNetworking.sendSpellVfx(level, "aon_ien_heal", plane.origin(), plane.origin().add(outward.scale(1.5)), rad, 12);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.4f, 1.1f);
    }

    private static void executeMinorAura(ServerPlayer caster, ServerLevel level, AonPlane plane,
                                         AonTemplate tpl, float sizeScale, boolean partial) {
        int dur = (int) ((partial ? 80 : 180) * (0.8f + 0.25f * sizeScale));
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.NIGHT_VISION, dur, 0));
        ModNetworking.sendSpellVfx(level, "aon_daa_burst", plane.origin(), plane.origin().add(0, 0.3, 0), 1.5f * sizeScale, 8);
        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1f, 1.3f);
    }

    private static void syncEffect(ActiveAonEffect eff, boolean remove) {
        SyncAonEffectPacket pkt = new SyncAonEffectPacket(
                eff.id, eff.effectType,
                eff.origin.x, eff.origin.y, eff.origin.z,
                (float) eff.dir.x, (float) eff.dir.y, (float) eff.dir.z,
                (float) eff.uAxis.x, (float) eff.uAxis.y, (float) eff.uAxis.z,
                (float) eff.vAxis.x, (float) eff.vAxis.y, (float) eff.vAxis.z,
                eff.sizeA, eff.sizeB,
                Mth.clamp(eff.ageTicks / (float) Math.max(1, eff.durationTicks), 0.0f, 1.0f),
                remove
        );
        PacketDistributor.sendToPlayersNear(
                eff.level, null, eff.origin.x, eff.origin.y, eff.origin.z, 96.0, pkt);
    }

    private static class ActiveAonEffect {
        final int id;
        final byte effectType;
        final ServerLevel level;
        final UUID ownerId;
        final Vec3 origin, dir, uAxis, vAxis;
        final float sizeA, sizeB, powerMul;
        final int durationTicks;
        int ageTicks = 0;
        BlockPos lightBlockPos = null;

        ActiveAonEffect(int id, byte effectType, ServerLevel level, UUID ownerId,
                        Vec3 origin, Vec3 dir, Vec3 uAxis, Vec3 vAxis,
                        float sizeA, float sizeB, int durationTicks, float powerMul) {
            this.id = id;
            this.effectType = effectType;
            this.level = level;
            this.ownerId = ownerId;
            this.origin = origin;
            this.dir = dir;
            this.uAxis = uAxis;
            this.vAxis = vAxis;
            this.sizeA = sizeA;
            this.sizeB = sizeB;
            this.durationTicks = durationTicks;
            this.powerMul = powerMul;
        }
    }
}
