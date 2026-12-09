package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.FrierenMagic;
import com.frieren.magic.network.SyncWaldgosePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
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
 * Gestiona los tornados de Waldgose anclados al suelo y su ignición en tormenta infernal mediante Daosdorg.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class WaldgoseTornadoManager {

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final List<TornadoInstance> ACTIVE = new CopyOnWriteArrayList<>();

    public static void spawnDetached(ServerPlayer caster, ServerLevel level, Vec3 eyePos, Vec3 lookDir) {
        Vec3 groundPos = findAimGroundPos(level, caster, eyePos, lookDir, 24.0);
        Vec3 flatDir = new Vec3(lookDir.x, 0.0, lookDir.z);
        if (flatDir.lengthSqr() < 1e-4) flatDir = new Vec3(0, 0, 1);
        flatDir = flatDir.normalize();

        TornadoInstance inst = new TornadoInstance(
                NEXT_ID.getAndIncrement(), level, caster.getUUID(), groundPos, flatDir.scale(0.16),
                4.2f, 15.5f, 100
        );
        ACTIVE.add(inst);
        sync(inst, false);
    }

    public static void startOrSteerSustained(ServerPlayer caster, ServerLevel level, Vec3 eyePos, Vec3 lookDir) {
        Vec3 targetGround = findAimGroundPos(level, caster, eyePos, lookDir, 24.0);
        TornadoInstance existing = findSustainedByOwner(caster.getUUID());
        if (existing == null) {
            Vec3 flatDir = new Vec3(lookDir.x, 0.0, lookDir.z);
            if (flatDir.lengthSqr() < 1e-4) flatDir = new Vec3(0, 0, 1);
            TornadoInstance inst = new TornadoInstance(
                    NEXT_ID.getAndIncrement(), level, caster.getUUID(), targetGround, flatDir.normalize().scale(0.10),
                    4.5f, 16.5f, 40
            );
            inst.sustained = true;
            ACTIVE.add(inst);
            sync(inst, false);
        } else {
            Vec3 toTarget = new Vec3(targetGround.x - existing.pos.x, 0.0, targetGround.z - existing.pos.z);
            double dist = toTarget.length();
            if (dist > 0.35) {
                existing.velocity = toTarget.normalize().scale(Math.min(0.32, dist * 0.14));
            } else {
                existing.velocity = Vec3.ZERO;
            }
            existing.lifeTicks = Math.max(existing.lifeTicks, 36);
            existing.lastSteerTick = level.getGameTime();
        }
    }

    public static void releaseSustained(ServerPlayer caster) {
        TornadoInstance existing = findSustainedByOwner(caster.getUUID());
        if (existing != null) {
            existing.sustained = false;
            Vec3 flatDir = new Vec3(caster.getLookAngle().x, 0.0, caster.getLookAngle().z);
            if (flatDir.lengthSqr() > 1e-4) {
                existing.velocity = flatDir.normalize().scale(0.15);
            }
            existing.lifeTicks = Math.max(existing.lifeTicks, 55);
        }
    }

    /**
     * Convierte en fuego infernal (Daosdorg) cualquier tornado de Waldgose activo dentro del alcance.
     * Devuelve cuántos tornados fueron encendidos.
     */
    public static int igniteNear(ServerPlayer caster, ServerLevel level, Vec3 origin, Vec3 lookDir, double maxRange) {
        int count = 0;
        for (TornadoInstance inst : ACTIVE) {
            if (inst.level != level) continue;
            double d = inst.pos.distanceTo(origin);
            if (d <= maxRange) {
                inst.ignited = true;
                inst.radius = Math.max(inst.radius, 5.8f);
                inst.height = Math.max(inst.height, 19.0f);
                inst.lifeTicks = Math.max(inst.lifeTicks, 110);
                inst.maxLifeTicks = Math.max(inst.maxLifeTicks, inst.ageTicks + inst.lifeTicks);
                count++;

                level.playSound(null, inst.pos.x, inst.pos.y + 2.0, inst.pos.z,
                        SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2.8f, 0.72f);
                level.playSound(null, inst.pos.x, inst.pos.y + 2.0, inst.pos.z,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.2f, 0.85f);
                level.sendParticles(ParticleTypes.FLAME, inst.pos.x, inst.pos.y + 2.5, inst.pos.z,
                        60, 2.8, 3.5, 2.8, 0.14);
                sync(inst, false);
            }
        }
        return count;
    }

    private static TornadoInstance findSustainedByOwner(UUID ownerId) {
        for (TornadoInstance inst : ACTIVE) {
            if (inst.sustained && inst.ownerId.equals(ownerId)) return inst;
        }
        return null;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;

        Iterator<TornadoInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            TornadoInstance inst = it.next();
            if (inst.level.getServer().overworld() == null) {
                ACTIVE.remove(inst);
                continue;
            }

            if (inst.sustained && (inst.level.getGameTime() - inst.lastSteerTick) > 6) {
                inst.sustained = false;
            }

            // Avance horizontal pegado al suelo
            double nx = inst.pos.x + inst.velocity.x;
            double nz = inst.pos.z + inst.velocity.z;
            double ny = snapToGroundY(inst.level, nx, inst.pos.y, nz);
            inst.pos = new Vec3(nx, ny, nz);

            applyTornadoPhysics(inst);

            inst.ageTicks++;
            inst.lifeTicks--;

            if (inst.ageTicks % 3 == 0) {
                sync(inst, false);
            }

            if (inst.lifeTicks <= 0) {
                sync(inst, true);
                ACTIVE.remove(inst);
            }
        }
    }

    private static void applyTornadoPhysics(TornadoInstance inst) {
        ServerLevel level = inst.level;
        Vec3 base = inst.pos;
        double pullR = inst.radius * (inst.ignited ? 2.15 : 1.85);
        double height = inst.height;

        AABB box = new AABB(
                base.x - pullR, base.y - 1.5, base.z - pullR,
                base.x + pullR, base.y + height + 2.0, base.z + pullR
        );

        // 1. Desviar proyectiles en el torbellino
        List<Projectile> projectiles = level.getEntitiesOfClass(Projectile.class, box, Entity::isAlive);
        for (Projectile p : projectiles) {
            Vec3 away = new Vec3(p.getX() - base.x, 0.25, p.getZ() - base.z);
            Vec3 swirl = new Vec3(-away.z, 0.5, away.x);
            if (swirl.lengthSqr() > 1e-4) {
                p.setDeltaMovement(swirl.normalize().scale(1.4));
                p.hasImpulse = true;
            }
        }

        // 2. Succión espiral, levantamiento y daño continuo
        List<Entity> entities = level.getEntities((Entity) null, box,
                e -> e.isAlive() && !e.getUUID().equals(inst.ownerId));
        for (Entity e : entities) {
            double dx = base.x - e.getX();
            double dz = base.z - e.getZ();
            double horizDist = Math.hypot(dx, dz);
            if (horizDist > pullR) continue;

            double falloff = 1.0 - (horizDist / pullR);
            Vec3 inward = horizDist > 0.4 ? new Vec3(dx / horizDist, 0.0, dz / horizDist).scale(0.18 + 0.24 * falloff) : Vec3.ZERO;
            Vec3 swirl = horizDist > 0.2 ? new Vec3(-dz / horizDist, 0.0, dx / horizDist).scale(0.28 + 0.20 * falloff) : Vec3.ZERO;
            double liftY = (e.getY() < base.y + height * 0.72) ? (0.14 + 0.16 * falloff) : -0.02;

            e.setDeltaMovement(e.getDeltaMovement().scale(0.76).add(inward).add(swirl).add(0.0, liftY, 0.0));
            e.hasImpulse = true;
            e.fallDistance = 0.0f;

            if (inst.ignited) {
                e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), 80));
            }
        }

        if (inst.ageTicks % (inst.ignited ? 4 : 5) == 0) {
            float dmg = inst.ignited ? 10.5f : 5.5f;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.getUUID().equals(inst.ownerId))) {
                double horiz = Math.hypot(target.getX() - base.x, target.getZ() - base.z);
                if (horiz <= pullR * 0.88) {
                    DefensiveBarrierSpell.notifyBarrierSpellHit(level, target, inst.ignited ? "vollzanbel" : "wind_fire", target.position().subtract(base));
                    MagicPractice.hit(level, inst.ownerId, target, inst.ignited ? level.damageSources().inFire() : level.damageSources().magic(), dmg);
                    if (inst.ignited) {
                        target.invulnerableTime = 0;
                    }
                }
            }
        }

        // 3. Partículas en el suelo y columna (polvo en Waldgose; llamas y humo en Daosdorg)
        if (inst.ageTicks % 2 == 0) {
            if (inst.ignited) {
                level.sendParticles(ParticleTypes.FLAME, base.x, base.y + 1.2, base.z, 8, inst.radius * 0.45, 2.4, inst.radius * 0.45, 0.08);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, base.x, base.y + 3.5, base.z, 5, inst.radius * 0.55, 4.0, inst.radius * 0.55, 0.04);
                level.sendParticles(ParticleTypes.LAVA, base.x, base.y + 1.0, base.z, 2, inst.radius * 0.35, 1.5, inst.radius * 0.35, 0.05);
            } else {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, base.x, base.y + 0.6, base.z, 4, inst.radius * 0.35, 0.8, inst.radius * 0.35, 0.03);
                level.sendParticles(ParticleTypes.POOF, base.x, base.y + 0.5, base.z, 4, inst.radius * 0.30, 0.5, inst.radius * 0.30, 0.06);
            }
        }

        if (inst.ageTicks % 12 == 0) {
            level.playSound(null, base.x, base.y + 2.0, base.z,
                    inst.ignited ? SoundEvents.BLAZE_AMBIENT : SoundEvents.ELYTRA_FLYING,
                    SoundSource.PLAYERS, 1.2f, inst.ignited ? 0.65f : 0.55f);
        }
    }

    public static Vec3 findAimGroundPos(ServerLevel level, ServerPlayer caster, Vec3 eyePos, Vec3 lookDir, double range) {
        Vec3 reach = eyePos.add(lookDir.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 target = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;
        double y = snapToGroundY(level, target.x, target.y + 3.0, target.z);
        return new Vec3(target.x, y, target.z);
    }

    private static double snapToGroundY(ServerLevel level, double x, double refY, double z) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int startY = Math.min(level.getMaxBuildHeight() - 2, (int) Math.floor(refY) + 4);
        int minY = Math.max(level.getMinBuildHeight() + 1, startY - 24);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos(bx, startY, bz);
        for (int y = startY; y >= minY; y--) {
            mpos.setY(y);
            if (!level.getBlockState(mpos).getCollisionShape(level, mpos).isEmpty()) {
                return y + 1.0;
            }
        }
        int hm = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        return Math.abs(hm - refY) <= 18.0 ? hm : refY;
    }

    private static void sync(TornadoInstance inst, boolean remove) {
        float lifeProgress = Math.min(1.0f, Math.max(0.0f, (float) inst.ageTicks / Math.max(1, inst.maxLifeTicks)));
        PacketDistributor.sendToPlayersNear(
                inst.level, null, inst.pos.x, inst.pos.y + 2.0, inst.pos.z, 96.0,
                new SyncWaldgosePacket(inst.id, inst.pos.x, inst.pos.y, inst.pos.z,
                        inst.radius, inst.height, inst.ignited, lifeProgress, remove)
        );
    }

    private static class TornadoInstance {
        final int id;
        final ServerLevel level;
        final UUID ownerId;
        Vec3 pos;
        Vec3 velocity;
        float radius;
        float height;
        boolean ignited = false;
        boolean sustained = false;
        long lastSteerTick = 0;
        int ageTicks = 0;
        int lifeTicks;
        int maxLifeTicks;

        TornadoInstance(int id, ServerLevel level, UUID ownerId, Vec3 pos, Vec3 velocity, float radius, float height, int lifeTicks) {
            this.id = id;
            this.level = level;
            this.ownerId = ownerId;
            this.pos = pos;
            this.velocity = velocity;
            this.radius = radius;
            this.height = height;
            this.lifeTicks = lifeTicks;
            this.maxLifeTicks = lifeTicks;
            this.lastSteerTick = level.getGameTime();
        }
    }
}
