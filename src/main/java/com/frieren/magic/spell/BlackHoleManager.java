package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.FrierenMagic;
import com.frieren.magic.network.SyncBlackHolePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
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
 * Manages launched Black Holes that travel to mid-range, hover for ~12 seconds aggressively
 * consuming blocks and entities (except the caster), and then detonate in a Supernova.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class BlackHoleManager {

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final List<LaunchedBlackHole> ACTIVE_HOLES = new CopyOnWriteArrayList<>();

    public static void launch(ServerPlayer owner, ServerLevel level, Vec3 startPos, Vec3 lookDir, float rs) {
        Vec3 reach = startPos.add(lookDir.scale(15.0));
        BlockHitResult hit = level.clip(new ClipContext(startPos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        Vec3 targetPos = (hit.getType() != HitResult.Type.MISS)
                ? hit.getLocation().subtract(lookDir.scale(1.5))
                : reach;

        int id = NEXT_ID.getAndIncrement();
        LaunchedBlackHole hole = new LaunchedBlackHole(id, level, owner.getUUID(), startPos, targetPos, rs);
        ACTIVE_HOLES.add(hole);
        syncHole(hole, false);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE_HOLES.isEmpty()) return;

        Iterator<LaunchedBlackHole> it = ACTIVE_HOLES.iterator();
        while (it.hasNext()) {
            LaunchedBlackHole hole = it.next();
            if (hole.level.getServer().overworld() == null) {
                ACTIVE_HOLES.remove(hole);
                continue;
            }

            if (!hole.inSupernova) {
                // Smoothly travel from cast position to mid-range hover position over 14 ticks
                if (hole.travelTicks < 14) {
                    hole.travelTicks++;
                    double t = hole.travelTicks / 14.0;
                    double ease = 1.0 - Math.pow(1.0 - t, 3.0);
                    hole.pos = hole.startPos.lerp(hole.targetPos, ease);
                }

                // Aggressive gravitational pull, damage, and block consumption
                applyGravitationalEffects(hole.level, hole.ownerId, hole.pos, hole.rs, hole.ageTicks);

                hole.ageTicks++;
                hole.lifeTicks--;

                if (hole.ageTicks % 4 == 0) {
                    syncHole(hole, false);
                }

                if (hole.lifeTicks <= 0) {
                    triggerSupernova(hole);
                }
            } else {
                hole.supernovaTicks++;
                float progress = Math.min(1.0f, hole.supernovaTicks / 28.0f);
                hole.supernovaProgress = progress;
                syncHole(hole, false);

                if (hole.supernovaTicks >= 28) {
                    syncHole(hole, true);
                    ACTIVE_HOLES.remove(hole);
                }
            }
        }
    }

    /**
     * Applies aggressive gravitational pull on ALL entities (except owner), core damage, and rapid terrain consumption.
     */
    public static void applyGravitationalEffects(ServerLevel level, UUID ownerId, Vec3 center, float rs, int tickCount) {
        double rsSq = rs * rs;
        double pullRadius = 7.0 + rs * 9.5 + rsSq * 3.5;
        AABB pullArea = new AABB(
                center.x - pullRadius, center.y - pullRadius, center.z - pullRadius,
                center.x + pullRadius, center.y + pullRadius, center.z + pullRadius
        );

        List<Entity> entities = level.getEntities((Entity) null, pullArea,
                e -> e.isAlive() && !e.getUUID().equals(ownerId));

        for (Entity entity : entities) {
            Vec3 diff = center.subtract(entity.position().add(0, entity.getBbHeight() * 0.4, 0));
            double dist = diff.length();
            if (dist > pullRadius) continue;

            double falloff = 1.0 - (dist / pullRadius);
            double strength = (0.20 + rs * 0.32 + rsSq * 0.14) * (0.40 + falloff * 1.60);
            Vec3 pullVec = dist > 0.2 ? diff.normalize().scale(strength) : Vec3.ZERO;

            // Slow orbiting swirl + inward suction
            Vec3 swirl = new Vec3(-diff.z, 0.0, diff.x);
            if (swirl.lengthSqr() > 1e-4) {
                swirl = swirl.normalize().scale(strength * 0.045);
            }

            entity.setDeltaMovement(entity.getDeltaMovement().scale(0.80).add(pullVec).add(swirl));
            entity.hasImpulse = true;
            entity.fallDistance = 0.0f;
        }

        // Core damage every 2 ticks (scales aggressively with Rs)
        if (tickCount % 2 == 0) {
            double dmgRadius = Math.max(2.0, 1.8 + rs * 2.8 + rsSq * 0.9);
            float damage = 8.0f + rs * 16.0f + (float) rsSq * 10.0f;
            AABB dmgArea = new AABB(
                    center.x - dmgRadius, center.y - dmgRadius, center.z - dmgRadius,
                    center.x + dmgRadius, center.y + dmgRadius, center.z + dmgRadius
            );
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, dmgArea,
                    e -> e.isAlive() && !e.getUUID().equals(ownerId) && e.position().distanceTo(center) <= dmgRadius);
            for (LivingEntity target : targets) {
                MagicPractice.hit(level, ownerId, target, level.damageSources().magic(), damage);
                target.invulnerableTime = 0;
            }
        }

        // Aggressive terrain consumption: scales strongly with Rs^2 so large black holes are devastating
        int consumeRadius = Math.max(2, (int) Math.ceil(1.6 + rs * 3.6 + rsSq * 1.35));
        int blocksToBreak = Math.min(180, Math.max(4, (int) (4 + rs * 18.0f + rsSq * 22.0f)));
        BlockPos centerBlock = BlockPos.containing(center);

        int broken = 0;
        for (int attempt = 0; attempt < blocksToBreak * 4 && broken < blocksToBreak; attempt++) {
            int dx = level.random.nextInt(consumeRadius * 2 + 1) - consumeRadius;
            int dy = level.random.nextInt(consumeRadius * 2 + 1) - consumeRadius;
            int dz = level.random.nextInt(consumeRadius * 2 + 1) - consumeRadius;
            if (dx * dx + dy * dy + dz * dz > consumeRadius * consumeRadius) continue;

            BlockPos target = centerBlock.offset(dx, dy, dz);
            BlockState state = level.getBlockState(target);
            if (!state.isAir() && state.getDestroySpeed(level, target) >= 0) {
                level.setBlockAndUpdate(target, Blocks.AIR.defaultBlockState());
                if (broken < 3) {
                    level.sendParticles(ParticleTypes.LARGE_SMOKE,
                            target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5,
                            2, 0.15, 0.15, 0.15, 0.02);
                }
                broken++;
            }
        }

        // Deep gravitational heartbeat sound
        if (tickCount % 14 == 0) {
            level.playSound(null, center.x, center.y, center.z,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.8f, 0.35f);
        }
    }

    private static void triggerSupernova(LaunchedBlackHole hole) {
        hole.inSupernova = true;
        hole.supernovaTicks = 1;
        hole.supernovaProgress = 0.04f;

        ServerLevel level = hole.level;
        Vec3 center = hole.pos;
        float rs = hole.rs;
        double rsSq = rs * rs;

        // 1. Massive supernova explosion damage & violent radial knockback (never hurts owner)
        double blastRadius = 10.0 + rs * 9.0 + rsSq * 4.5;
        float blastDamage = 40.0f + rs * 42.0f + (float) rsSq * 24.0f;
        AABB blastArea = new AABB(
                center.x - blastRadius, center.y - blastRadius, center.z - blastRadius,
                center.x + blastRadius, center.y + blastRadius, center.z + blastRadius
        );

        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, blastArea,
                e -> e.isAlive() && !e.getUUID().equals(hole.ownerId));

        for (LivingEntity victim : victims) {
            double dist = victim.position().distanceTo(center);
            if (dist > blastRadius) continue;

            float falloff = (float) Math.max(0.25, 1.0 - (dist / blastRadius));
            MagicPractice.hit(level, hole.ownerId, victim, level.damageSources().explosion(null, null), blastDamage * falloff);

            Vec3 away = victim.position().subtract(center);
            if (away.lengthSqr() < 0.01) away = new Vec3(0, 1, 0);
            away = away.normalize();
            double launchSpeed = (2.1 + rs * 0.95 + rsSq * 0.25) * falloff;
            victim.setDeltaMovement(away.x * launchSpeed, Math.max(0.75, away.y * launchSpeed + 0.65), away.z * launchSpeed);
            victim.hasImpulse = true;
        }

        // 2. Carve out supernova crater (scales aggressively with Rs)
        int craterR = Math.min(16, Math.max(2, (int) Math.ceil(1.8 + rs * 3.2 + rsSq * 1.35)));
        BlockPos cPos = BlockPos.containing(center);
        for (int dx = -craterR; dx <= craterR; dx++) {
            for (int dy = -craterR; dy <= craterR; dy++) {
                for (int dz = -craterR; dz <= craterR; dz++) {
                    if (dx * dx + dy * dy + dz * dz <= craterR * craterR) {
                        BlockPos bp = cPos.offset(dx, dy, dz);
                        BlockState st = level.getBlockState(bp);
                        if (!st.isAir() && st.getDestroySpeed(level, bp) >= 0) {
                            level.setBlock(bp, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }

        // 3. Supernova audio & flash particles
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.5f, 0.55f);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3.0f, 0.45f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 3, 1.5, 1.5, 1.5, 0);
        level.sendParticles(ParticleTypes.FLASH, center.x, center.y, center.z, 4, 0.5, 0.5, 0.5, 0);

        syncHole(hole, false);
    }

    private static void syncHole(LaunchedBlackHole hole, boolean remove) {
        PacketDistributor.sendToPlayersNear(
                hole.level, null, hole.pos.x, hole.pos.y, hole.pos.z, 96.0,
                new SyncBlackHolePacket(hole.id, hole.pos.x, hole.pos.y, hole.pos.z, hole.rs, hole.supernovaProgress, remove)
        );
    }

    private static class LaunchedBlackHole {
        final int id;
        final ServerLevel level;
        final UUID ownerId;
        final Vec3 startPos;
        final Vec3 targetPos;
        final float rs;
        Vec3 pos;
        int travelTicks = 0;
        int ageTicks = 0;
        int lifeTicks = 240; // 12 seconds before supernova
        boolean inSupernova = false;
        int supernovaTicks = 0;
        float supernovaProgress = 0.0f;

        LaunchedBlackHole(int id, ServerLevel level, UUID ownerId, Vec3 startPos, Vec3 targetPos, float rs) {
            this.id = id;
            this.level = level;
            this.ownerId = ownerId;
            this.startPos = startPos;
            this.targetPos = targetPos;
            this.pos = startPos;
            this.rs = rs;
        }
    }
}
