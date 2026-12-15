package com.frieren.magic.spell;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.network.SyncNephtearPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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

import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Gestiona las lanzas de hielo flotantes y ráfagas de alta velocidad de Nephtear (Lawine).
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class NephtearManager {

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final List<NephtearCaster> ACTIVE_CASTERS = new CopyOnWriteArrayList<>();
    private static final List<FlyingSpear> FLYING_SPEARS = new CopyOnWriteArrayList<>();
    public static final int HALO_SPEAR_COUNT = 10;

    public static void startOrTickSustained(ServerPlayer caster, ServerLevel level, int activeTicks) {
        NephtearCaster inst = findByCaster(caster.getUUID());
        Vec3 target = findAimPoint(level, caster, 38.0);

        if (inst == null) {
            inst = new NephtearCaster(NEXT_ID.getAndIncrement(), level, caster.getUUID(), caster.getId(), target);
            ACTIVE_CASTERS.add(inst);
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1.45f);
        }

        inst.lastTickSeen = level.getGameTime();
        inst.targetPos = target;

        if (activeTicks < 10) {
            inst.phase = 0;
            inst.phaseTick = activeTicks;
        } else {
            inst.phase = 1;
            inst.phaseTick = activeTicks - 10;
            if (inst.phaseTick % 3 == 0) {
                int slot = (inst.phaseTick / 3) % HALO_SPEAR_COUNT;
                launchSpearFromSlot(caster, level, target, slot);
            }
        }

        syncCaster(inst, false);
    }

    public static void fireQuickVolley(ServerPlayer caster, ServerLevel level, int count) {
        Vec3 target = findAimPoint(level, caster, 38.0);
        for (int i = 0; i < count; i++) {
            launchSpearFromSlot(caster, level, target, i % HALO_SPEAR_COUNT);
        }
    }

    public static void stopForCaster(ServerPlayer caster) {
        NephtearCaster inst = findByCaster(caster.getUUID());
        if (inst != null) {
            syncCaster(inst, true);
            ACTIVE_CASTERS.remove(inst);
        }
    }

    public static void launchSpearFromSlot(ServerPlayer caster, ServerLevel level, Vec3 target, int slot) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        Vec3 origin = computeHaloSpearPos(eye, look, slot, HALO_SPEAR_COUNT);

        Vec3 dir = target.subtract(origin);
        if (dir.lengthSqr() < 1e-4) dir = look;
        dir = dir.normalize();

        double dist = Math.min(38.0, Math.max(8.0, origin.distanceTo(target)));
        Vec3 visualEnd = origin.add(dir.scale(dist));
        int travelTicks = Math.max(4, Math.min(16, (int) Math.ceil(dist / 2.6)));

        FLYING_SPEARS.add(new FlyingSpear(level, caster.getUUID(), origin, dir.scale(2.6), travelTicks + 2));
        ModNetworking.sendSpellVfx(level, "nephtear_spear", origin, visualEnd, 0.45f, travelTicks);

        level.playSound(null, origin.x, origin.y, origin.z,
                SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.9f, 1.65f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, origin.x, origin.y, origin.z,
                4, 0.12, 0.12, 0.12, 0.04);
    }

    public static Vec3 computeHaloSpearPos(Vec3 eyePos, Vec3 look, int slot, int total) {
        Vec3 fwd = look.lengthSqr() > 1e-4 ? look.normalize() : new Vec3(0, 0, 1);
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = fwd.cross(worldUp).normalize();
        Vec3 up = right.cross(fwd).normalize();

        // Arco amplio alrededor y delante del lanzador (como Lawine en el anime)
        double frac = (double) slot / Math.max(1, total);
        double ang = (frac - 0.5) * Math.PI * 1.45;
        double sideR = 1.65 + (slot % 2) * 0.55;
        double vert = ((slot % 3) - 1) * 0.65 + Math.cos(ang * 2.0) * 0.25;
        double fwdOff = 1.55 + Math.cos(ang) * 0.65;

        return eyePos
                .add(fwd.scale(fwdOff))
                .add(right.scale(Math.sin(ang) * sideR))
                .add(up.scale(vert));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        long now = 0L;
        Iterator<NephtearCaster> cit = ACTIVE_CASTERS.iterator();
        while (cit.hasNext()) {
            NephtearCaster inst = cit.next();
            if (inst.level.getServer().overworld() == null) {
                ACTIVE_CASTERS.remove(inst);
                continue;
            }
            now = inst.level.getGameTime();
            ServerPlayer caster = inst.level.getServer().getPlayerList().getPlayer(inst.casterUuid);
            if (caster == null || !caster.isAlive() || caster.level() != inst.level || (now - inst.lastTickSeen) > 4) {
                syncCaster(inst, true);
                ACTIVE_CASTERS.remove(inst);
            }
        }

        if (FLYING_SPEARS.isEmpty()) return;
        Iterator<FlyingSpear> sit = FLYING_SPEARS.iterator();
        while (sit.hasNext()) {
            FlyingSpear spear = sit.next();
            if (spear.level.getServer().overworld() == null) {
                FLYING_SPEARS.remove(spear);
                continue;
            }
            Vec3 next = spear.pos.add(spear.vel);
            boolean hit = checkSpearCollision(spear, spear.pos, next);
            spear.pos = next;
            spear.lifeTicks--;
            if (hit || spear.lifeTicks <= 0) {
                FLYING_SPEARS.remove(spear);
            }
        }
    }

    private static boolean checkSpearCollision(FlyingSpear spear, Vec3 from, Vec3 to) {
        ServerLevel level = spear.level;
        AABB sweep = new AABB(from, to).inflate(0.75);
        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, sweep,
                e -> e.isAlive() && !e.getUUID().equals(spear.ownerId) && !e.isSpectator());

        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        Vec3 bestPos = to;
        for (LivingEntity e : entities) {
            var opt = e.getBoundingBox().inflate(0.45).clip(from, to);
            if (opt.isPresent()) {
                double d = from.distanceToSqr(opt.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                    bestPos = opt.get();
                }
            }
        }

        BlockHitResult blockHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty()));
        double blockDist = (blockHit.getType() != HitResult.Type.MISS) ? from.distanceToSqr(blockHit.getLocation()) : Double.MAX_VALUE;

        var owner = level.getServer().getPlayerList().getPlayer(spear.ownerId);
        Vec3 limit = bestDist <= blockDist && best != null ? bestPos
                : blockHit.getType() == HitResult.Type.MISS ? to : blockHit.getLocation();
        var shield = BarrierPlane.first(level, owner, from, limit, 1);
        if (shield != null) {
            DefensiveBarrierSpell.absorb(level, shield, "nephtear", 1.6f);
            return true;
        }
        if (best != null && bestDist <= blockDist) {
            DefensiveBarrierSpell.tracedHit(owner, best, level.damageSources().magic(), 8.0f);
            best.invulnerableTime = 0;
            best.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
            best.setTicksFrozen(Math.min(200, best.getTicksFrozen() + 70));
            spawnImpactBurst(level, bestPos);
            return true;
        }
        if (blockHit.getType() != HitResult.Type.MISS) {
            spawnImpactBurst(level, blockHit.getLocation());
            return true;
        }
        return false;
    }

    private static void spawnImpactBurst(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 14, 0.35, 0.35, 0.35, 0.08);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.1f, 1.45f);
        ModNetworking.sendSpellVfx(level, "nephtear_impact", pos, pos.add(0, 1, 0), 1.2f, 12);
    }

    private static Vec3 findAimPoint(ServerLevel level, ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle().normalize();
        Vec3 reach = eye.add(look.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(eye, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 end = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;
        double bestDist = eye.distanceTo(end);

        AABB box = new AABB(eye, end).inflate(1.5);
        for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != caster && e.isAlive())) {
            var opt = cand.getBoundingBox().inflate(0.55).clip(eye, end);
            if (opt.isPresent()) {
                double d = eye.distanceTo(opt.get());
                if (d < bestDist) {
                    bestDist = d;
                    end = cand.getBoundingBox().getCenter();
                }
            }
        }
        return end;
    }

    private static NephtearCaster findByCaster(UUID uuid) {
        for (NephtearCaster inst : ACTIVE_CASTERS) {
            if (inst.casterUuid.equals(uuid)) return inst;
        }
        return null;
    }

    private static void syncCaster(NephtearCaster inst, boolean remove) {
        PacketDistributor.sendToPlayersNear(
                inst.level, null, inst.targetPos.x, inst.targetPos.y, inst.targetPos.z, 80.0,
                new SyncNephtearPacket(inst.id, inst.casterEntityId, inst.phase, inst.phaseTick,
                        inst.targetPos.x, inst.targetPos.y, inst.targetPos.z, remove)
        );
        ServerPlayer caster = inst.level.getServer().getPlayerList().getPlayer(inst.casterUuid);
        if (caster != null) {
            PacketDistributor.sendToPlayer(caster,
                    new SyncNephtearPacket(inst.id, inst.casterEntityId, inst.phase, inst.phaseTick,
                            inst.targetPos.x, inst.targetPos.y, inst.targetPos.z, remove));
        }
    }

    private static class NephtearCaster {
        final int id;
        final ServerLevel level;
        final UUID casterUuid;
        final int casterEntityId;
        Vec3 targetPos;
        byte phase = 0;
        int phaseTick = 0;
        long lastTickSeen;

        NephtearCaster(int id, ServerLevel level, UUID casterUuid, int casterEntityId, Vec3 targetPos) {
            this.id = id;
            this.level = level;
            this.casterUuid = casterUuid;
            this.casterEntityId = casterEntityId;
            this.targetPos = targetPos;
            this.lastTickSeen = level.getGameTime();
        }
    }

    private static class FlyingSpear {
        final ServerLevel level;
        final UUID ownerId;
        Vec3 pos;
        final Vec3 vel;
        int lifeTicks;

        FlyingSpear(ServerLevel level, UUID ownerId, Vec3 pos, Vec3 vel, int lifeTicks) {
            this.level = level;
            this.ownerId = ownerId;
            this.pos = pos;
            this.vel = vel;
            this.lifeTicks = lifeTicks;
        }
    }
}
