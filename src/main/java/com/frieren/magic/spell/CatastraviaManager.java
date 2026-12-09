package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.network.SyncCatastraviaPacket;
import com.frieren.magic.network.SyncCatastraviaShotsPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Gestor de instancias activas de Catastravia en el servidor (modo sostenido).
 * Fases mientras se mantiene pulsado:
 *  - PHASE_CHARGE (0): ~3s de carga con estrellas doradas orbitando.
 *  - PHASE_BURST (1): ráfaga continua de agujas/rayos dorados hacia el objetivo hasta soltar.
 *  - PHASE_BARRIER_SHATTER (3): si impacta sobre DefensiveBarrierSpell, rompe la barrera.
 * Sin explosión final.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class CatastraviaManager {

    public static final byte PHASE_CHARGE = 0;
    public static final byte PHASE_BURST = 1;
    public static final byte PHASE_BARRIER_SHATTER = 3;

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final List<CatastraviaInstance> ACTIVE = new CopyOnWriteArrayList<>();

    public static void startOrTickSustained(ServerPlayer caster, ServerLevel level, int activeTicks) {
        CatastraviaInstance inst = findByCaster(caster.getUUID());
        int chargeTicks = Math.max(10, (int) Math.round(ModConfig.CATASTRAVIA_CHARGE_SEC.get() * 20.0));

        if (inst == null) {
            int id = NEXT_ID.getAndIncrement();
            Vec3 origin = caster.getEyePosition();
            TargetResult tr = findTarget(level, caster);
            int fociCount = Math.max(1, ModConfig.CATASTRAVIA_FOCI_COUNT.get());
            int cadence = Math.max(1, ModConfig.CATASTRAVIA_CADENCE_TICKS.get());
            inst = new CatastraviaInstance(id, level, caster.getUUID(), caster.getId(), origin, tr.pos, tr.entityId, chargeTicks, fociCount, cadence);
            ACTIVE.add(inst);
            sendDebug(caster, "CARGA (" + String.format("%.1fs", chargeTicks / 20.0) + ")");
        }

        inst.lastTickSeen = level.getGameTime();
        inst.origin = caster.getEyePosition();
        TargetResult tr = findTarget(level, caster);
        inst.targetPos = tr.pos;
        inst.targetEntityId = tr.entityId;

        if (activeTicks < inst.chargeTicks) {
            inst.phase = PHASE_CHARGE;
            inst.phaseTick = activeTicks;
        } else {
            int burstTick = activeTicks - inst.chargeTicks;
            int maxBurstTicks = Math.max(20, (int) Math.round(ModConfig.CATASTRAVIA_BURST_DURATION_SEC.get() * 20.0));
            if (burstTick > maxBurstTicks) {
                caster.stopUsingItem();
                stopForCaster(caster);
                return;
            }
            if (inst.phase == PHASE_CHARGE) {
                inst.phase = PHASE_BURST;
                level.playSound(null, inst.origin.x, inst.origin.y, inst.origin.z,
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0f, 1.4f);
                sendDebug(caster, "RÁFAGA DE AGUJAS POR FOCO");
            }
            inst.phaseTick = burstTick;

            fireNeedlesForTick(inst, caster, burstTick);
            if (burstTick % 5 == 0) {
                level.playSound(null, inst.origin.x, inst.origin.y, inst.origin.z,
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.9f, 1.65f);
            }
        }

        sync(inst, false);
    }

    public static void stopForCaster(ServerPlayer caster) {
        CatastraviaInstance inst = findByCaster(caster.getUUID());
        if (inst != null) {
            sync(inst, true);
            ACTIVE.remove(inst);
            sendDebug(caster, "FIN DE RÁFAGA");
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;

        Iterator<CatastraviaInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            CatastraviaInstance inst = it.next();
            if (inst.level.getServer().overworld() == null) {
                ACTIVE.remove(inst);
                continue;
            }
            ServerPlayer caster = inst.level.getServer().getPlayerList().getPlayer(inst.casterUuid);
            tickServerNeedles(inst, caster);

            long now = inst.level.getGameTime();
            // Si el jugador dejó de mantener (p. ej. desconexión o cambio de ítem)
            if (caster == null || !caster.isAlive() || caster.level() != inst.level || (now - inst.lastTickSeen) > 4) {
                sync(inst, true);
                ACTIVE.remove(inst);
            }
        }
    }

    private static CatastraviaInstance findByCaster(UUID uuid) {
        for (CatastraviaInstance inst : ACTIVE) {
            if (inst.casterUuid.equals(uuid)) return inst;
        }
        return null;
    }

    private static void fireNeedlesForTick(CatastraviaInstance inst, ServerPlayer caster, int burstTick) {
        int fociCount = inst.focusOffsets.length;
        int cadence = Math.max(1, ModConfig.CATASTRAVIA_CADENCE_TICKS.get());
        int maxPerTick = Math.max(1, ModConfig.CATASTRAVIA_MAX_NEEDLES_PER_TICK.get());
        int maxPerPlayer = Math.max(5, ModConfig.CATASTRAVIA_MAX_NEEDLES_PER_PLAYER.get());
        double spreadRad = Math.toRadians(ModConfig.CATASTRAVIA_SPREAD_DEG.get());
        float speed = ModConfig.CATASTRAVIA_NEEDLE_SPEED.get().floatValue();
        float lifeSec = ModConfig.CATASTRAVIA_NEEDLE_LIFE_SEC.get().floatValue();
        float chargeSec = inst.chargeTicks / 20.0f;
        float smoothContinuous = (burstTick / 20.0f) + chargeSec;

        Vec3 toTarget = inst.targetPos.subtract(inst.origin);
        Vec3 fwd = toTarget.lengthSqr() > 1e-4 ? toTarget.normalize() : caster.getLookAngle().normalize();
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = fwd.cross(worldUp).normalize();
        Vec3 up = right.cross(fwd).normalize();
        Vec3 haloCenter = inst.origin.add(fwd.scale(2.15));

        Vec3 aimPoint = inst.targetPos;
        if (inst.targetEntityId >= 0) {
            Entity te = inst.level.getEntity(inst.targetEntityId);
            if (te != null && te.isAlive()) {
                aimPoint = te.getBoundingBox().getCenter();
            }
        }

        List<SyncCatastraviaShotsPacket.Shot> batchShots = new ArrayList<>();
        int startFocus = burstTick % fociCount;

        for (int step = 0; step < fociCount; step++) {
            int f = (startFocus + step) % fociCount;
            if ((burstTick + inst.focusOffsets[f]) % cadence != 0) continue;
            if (batchShots.size() >= maxPerTick || inst.activeNeedles.size() >= maxPerPlayer) break;

            // Posición exacta del foco en su órbita
            double baseAng = (Math.PI * 2.0 * f / fociCount) + smoothContinuous * (1.25 + (f % 3) * 0.25);
            double orbitR = 1.58 + 0.12 * Math.sin(smoothContinuous * 4.0 + f);
            double depthOffset = Math.sin(baseAng * 2.0 + f) * 0.28;
            Vec3 focusPos = haloCenter
                    .add(right.scale(Math.cos(baseAng) * orbitR))
                    .add(up.scale(Math.sin(baseAng) * orbitR * 0.88))
                    .add(fwd.scale(depthOffset));

            int seed = (inst.id * 73856093) ^ (burstTick * 19349663) ^ (f * 83492791);
            Random rand = new Random(seed);

            Vec3 baseDir = aimPoint.subtract(focusPos);
            if (baseDir.lengthSqr() < 1e-4) baseDir = fwd;
            baseDir = baseDir.normalize();

            // Dispersión pequeña en cono (±spreadDeg)
            Vec3 bRight = baseDir.cross(Math.abs(baseDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 bUp = bRight.cross(baseDir).normalize();
            double ang = rand.nextDouble() * Math.PI * 2.0;
            double coneTan = Math.tan(spreadRad) * Math.sqrt(rand.nextDouble());
            Vec3 shotDir = baseDir
                    .add(bRight.scale(Math.cos(ang) * coneTan))
                    .add(bUp.scale(Math.sin(ang) * coneTan))
                    .normalize();

            inst.activeNeedles.add(new ServerNeedle((byte) f, focusPos, aimPoint, shotDir, speed, lifeSec, inst.targetEntityId, seed));
            batchShots.add(new SyncCatastraviaShotsPacket.Shot(
                    (byte) f,
                    (float) focusPos.x, (float) focusPos.y, (float) focusPos.z,
                    (float) shotDir.x, (float) shotDir.y, (float) shotDir.z,
                    seed
            ));
        }

        if (!batchShots.isEmpty()) {
            double maxDistSq = Math.pow(ModConfig.CATASTRAVIA_RENDER_DISTANCE.get() + 32.0, 2.0);
            SyncCatastraviaShotsPacket pkt = new SyncCatastraviaShotsPacket(
                    inst.id, inst.targetEntityId, aimPoint.x, aimPoint.y, aimPoint.z, batchShots);
            for (ServerPlayer player : inst.level.players()) {
                if (player.position().distanceToSqr(inst.origin) <= maxDistSq
                        || player.position().distanceToSqr(aimPoint) <= maxDistSq) {
                    PacketDistributor.sendToPlayer(player, pkt);
                }
            }
        }
    }

    private static void tickServerNeedles(CatastraviaInstance inst, ServerPlayer caster) {
        if (inst.activeNeedles.isEmpty()) return;

        float dt = 0.05f;
        float needleDmg = Math.max(0.5f, ModConfig.CATASTRAVIA_NEEDLE_DAMAGE.get().floatValue() * 0.22f);
        boolean ignoreInvuln = ModConfig.CATASTRAVIA_IGNORE_INVULNERABILITY.get();
        Map<Integer, Float> tickDamageAccum = ignoreInvuln ? null : new HashMap<>();
        boolean shatteredAny = false;

        Iterator<ServerNeedle> it = inst.activeNeedles.iterator();
        while (it.hasNext()) {
            ServerNeedle n = it.next();
            n.age += dt;
            if (n.age >= n.maxAge) {
                it.remove();
                continue;
            }

            // Guiado suave del punto final hacia el objetivo
            LivingEntity homingTarget = findHomingTarget(inst.level, n.pos, n.aimEnd.subtract(n.pos), n.targetEntityId, caster);
            if (homingTarget != null) {
                n.aimEnd = n.aimEnd.lerp(homingTarget.getBoundingBox().getCenter(), 0.35);
            }

            double nextT = Math.min(1.15, n.curveT + (n.speed * dt) / n.arcLen);
            Vec3 nextPos = evalQuadBezier(n.origin, n.midCtrl, n.aimEnd, (float) Math.min(1.0, nextT));
            if (nextT > 1.0) {
                Vec3 endTan = n.aimEnd.subtract(n.midCtrl);
                if (endTan.lengthSqr() > 1e-4) {
                    nextPos = n.aimEnd.add(endTan.normalize().scale((nextT - 1.0) * n.arcLen));
                }
            }

            // Raycast de bloques
            BlockHitResult blockHit = inst.level.clip(new ClipContext(n.pos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            Vec3 segEnd = (blockHit.getType() != HitResult.Type.MISS) ? blockHit.getLocation() : nextPos;

            // Raycast de entidades
            AABB segBox = new AABB(n.pos, segEnd).inflate(0.65);
            LivingEntity hitEntity = null;
            double bestDistSq = n.pos.distanceToSqr(segEnd);
            for (LivingEntity cand : inst.level.getEntitiesOfClass(LivingEntity.class, segBox,
                    e -> e != caster && e.isAlive() && !e.isSpectator())) {
                var opt = cand.getBoundingBox().inflate(0.55).clip(n.pos, segEnd);
                if (opt.isPresent()) {
                    double dSq = n.pos.distanceToSqr(opt.get());
                    if (dSq <= bestDistSq) {
                        bestDistSq = dSq;
                        hitEntity = cand;
                    }
                }
            }

            if (hitEntity != null) {
                boolean hadPlayerBarrier = hitEntity instanceof ServerPlayer sp && DefensiveBarrierSpell.isBarrierActive(sp.getUUID());
                boolean hadDummyBarrier = hitEntity instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy
                        && dummy.isDefensiveBarrierActive();

                if (hadPlayerBarrier || hadDummyBarrier) {
                    DefensiveBarrierSpell.notifyBarrierSpellHit(inst.level, hitEntity, "catastravia", n.aimEnd.subtract(n.pos));
                }

                if (ignoreInvuln) {
                    hitEntity.invulnerableTime = 0;
                    MagicPractice.hit(caster, hitEntity, inst.level.damageSources().magic(), needleDmg);
                } else {
                    tickDamageAccum.merge(hitEntity.getId(), needleDmg, Float::sum);
                }

                // Solo se marca rotura si la barrera realmente se quedó sin maná tras el impacto (no instantáneamente)
                if (hadPlayerBarrier && hitEntity instanceof ServerPlayer sp && !DefensiveBarrierSpell.isBarrierActive(sp.getUUID())) {
                    shatteredAny = true;
                } else if (hadDummyBarrier && hitEntity instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy
                        && !dummy.isDefensiveBarrierActive()) {
                    shatteredAny = true;
                }
                it.remove();
            } else if (blockHit.getType() != HitResult.Type.MISS) {
                it.remove();
            } else {
                n.pos = nextPos;
                n.curveT = nextT;
            }
        }

        if (tickDamageAccum != null && !tickDamageAccum.isEmpty()) {
            for (var entry : tickDamageAccum.entrySet()) {
                Entity e = inst.level.getEntity(entry.getKey());
                if (e instanceof LivingEntity le && le.isAlive()) {
                    MagicPractice.hit(caster, le, inst.level.damageSources().magic(), entry.getValue());
                }
            }
        }

        if (shatteredAny) {
            inst.barrierShattered = true;
            inst.phase = PHASE_BARRIER_SHATTER;
            if (caster != null) sendDebug(caster, "BARRERA DEFENSIVA ROTA");
        } else if (inst.phase == PHASE_BARRIER_SHATTER) {
            inst.phase = PHASE_BURST;
        }
    }

    private static LivingEntity findHomingTarget(ServerLevel level, Vec3 pos, Vec3 vel, int preferredId, ServerPlayer caster) {
        if (preferredId >= 0) {
            Entity e = level.getEntity(preferredId);
            if (e instanceof LivingEntity le && le.isAlive() && e != caster) {
                return le;
            }
        }
        Vec3 fwd = vel.lengthSqr() > 1e-4 ? vel.normalize() : new Vec3(0, 0, 1);
        AABB search = AABB.ofSize(pos.add(fwd.scale(10.0)), 14.0, 14.0, 14.0);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, search,
                e -> e != caster && e.isAlive() && !e.isSpectator())) {
            Vec3 to = cand.getBoundingBox().getCenter().subtract(pos);
            double d = to.length();
            if (d < 0.2 || fwd.dot(to.normalize()) < 0.72) continue;
            if (d < bestScore) {
                bestScore = d;
                best = cand;
            }
        }
        return best;
    }

    private static TargetResult findTarget(ServerLevel level, ServerPlayer caster) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        double range = ModConfig.CATASTRAVIA_RANGE.get();
        Vec3 reach = eye.add(look.scale(range));

        BlockHitResult blockHit = level.clip(new ClipContext(eye, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 end = (blockHit.getType() != HitResult.Type.MISS) ? blockHit.getLocation() : reach;
        double bestDist = eye.distanceTo(end);
        int bestEntityId = -1;

        AABB box = new AABB(eye, end).inflate(2.0);
        for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != caster && e.isAlive())) {
            var hit = cand.getBoundingBox().inflate(0.8).clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceTo(hit.get());
                if (d < bestDist) {
                    bestDist = d;
                    end = cand.getBoundingBox().getCenter();
                    bestEntityId = cand.getId();
                }
            }
        }
        return new TargetResult(end, bestEntityId);
    }

    private static void sync(CatastraviaInstance inst, boolean remove) {
        double maxDistSq = Math.pow(ModConfig.CATASTRAVIA_RENDER_DISTANCE.get() + 32.0, 2.0);
        SyncCatastraviaPacket pkt = new SyncCatastraviaPacket(
                inst.id, inst.casterEntityId, inst.phase, inst.phaseTick,
                inst.origin.x, inst.origin.y, inst.origin.z,
                inst.targetPos.x, inst.targetPos.y, inst.targetPos.z,
                inst.targetEntityId, inst.barrierShattered, remove
        );
        for (ServerPlayer player : inst.level.players()) {
            if (player.position().distanceToSqr(inst.origin) <= maxDistSq
                    || player.position().distanceToSqr(inst.targetPos) <= maxDistSq) {
                PacketDistributor.sendToPlayer(player, pkt);
            }
        }
    }

    private static void sendDebug(ServerPlayer caster, String msg) {
        if (ModConfig.CATASTRAVIA_DEBUG_MESSAGES.get()) {
            caster.displayClientMessage(Component.literal("§6[Catastravia] §f" + msg), false);
        }
    }

    private record TargetResult(Vec3 pos, int entityId) {}

    public static Vec3 computeNeedleMidCtrl(Vec3 origin, Vec3 aimEnd, Vec3 shotDir, int seed) {
        Vec3 toEnd = aimEnd.subtract(origin);
        double dist = Math.max(4.0, toEnd.length());
        Vec3 fwd = toEnd.lengthSqr() > 1e-4 ? toEnd.normalize() : shotDir;
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = fwd.cross(worldUp).normalize();
        Vec3 up = right.cross(fwd).normalize();

        Random r = new Random(seed * 7919L + 131L);
        double ang = r.nextDouble() * Math.PI * 2.0;
        double arcMag = 3.2 + r.nextDouble() * 3.6;
        Vec3 radial = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang))).normalize();
        return origin.lerp(aimEnd, 0.36)
                .add(shotDir.scale(dist * 0.24))
                .add(radial.scale(arcMag));
    }

    public static Vec3 evalQuadBezier(Vec3 p0, Vec3 p1, Vec3 p2, float t) {
        float inv = 1.0f - t;
        return p0.scale(inv * inv).add(p1.scale(2.0f * inv * t)).add(p2.scale(t * t));
    }

    private static class ServerNeedle {
        final byte focusIndex;
        final Vec3 origin;
        final Vec3 midCtrl;
        Vec3 aimEnd;
        Vec3 pos;
        final float speed;
        final double arcLen;
        double curveT = 0.0;
        float age = 0.0f;
        final float maxAge;
        final int targetEntityId;

        ServerNeedle(byte focusIndex, Vec3 origin, Vec3 aimEnd, Vec3 shotDir, float speed, float maxAge, int targetEntityId, int seed) {
            this.focusIndex = focusIndex;
            this.origin = origin;
            this.aimEnd = aimEnd;
            this.pos = origin;
            this.speed = speed;
            this.maxAge = maxAge;
            this.targetEntityId = targetEntityId;
            this.midCtrl = computeNeedleMidCtrl(origin, aimEnd, shotDir, seed);
            this.arcLen = Math.max(4.0, origin.distanceTo(this.midCtrl) + this.midCtrl.distanceTo(aimEnd));
        }
    }

    private static class CatastraviaInstance {
        final int id;
        final ServerLevel level;
        final UUID casterUuid;
        final int casterEntityId;
        final int chargeTicks;
        final int[] focusOffsets;
        final List<ServerNeedle> activeNeedles = new ArrayList<>();
        Vec3 origin;
        Vec3 targetPos;
        int targetEntityId;
        byte phase = PHASE_CHARGE;
        int phaseTick = 0;
        long lastTickSeen = 0;
        boolean barrierShattered = false;

        CatastraviaInstance(int id, ServerLevel level, UUID casterUuid, int casterEntityId,
                            Vec3 origin, Vec3 targetPos, int targetEntityId, int chargeTicks,
                            int fociCount, int cadence) {
            this.id = id;
            this.level = level;
            this.casterUuid = casterUuid;
            this.casterEntityId = casterEntityId;
            this.origin = origin;
            this.targetPos = targetPos;
            this.targetEntityId = targetEntityId;
            this.chargeTicks = chargeTicks;
            this.focusOffsets = new int[fociCount];
            Random offsetRand = new Random(id * 31337L + System.nanoTime());
            for (int i = 0; i < fociCount; i++) {
                this.focusOffsets[i] = offsetRand.nextInt(Math.max(1, cadence));
            }
        }
    }
}
