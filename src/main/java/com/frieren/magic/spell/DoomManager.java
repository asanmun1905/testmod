package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.network.SyncDoomPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
 * Gestor del hechizo "Doom": cataclismo gravitatorio de 5 fases
 * (1 Carga -> 2 Formación -> 3 Apertura -> 4 Succión -> 5 Colapso/Supernova).
 * Máximo 1 activo por lanzador, nunca daña al lanzador y consume bloques por lotes.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class DoomManager {

    public static final byte PHASE_CHARGE = 1;
    public static final byte PHASE_FORMATION = 2;
    public static final byte PHASE_OPENING = 3;
    public static final byte PHASE_SUCTION = 4;
    public static final byte PHASE_COLLAPSE = 5;

    private static final int CHARGE_TICKS = 22;     // 1.1s muy pequeño en la mano
    private static final int FORMATION_TICKS = 42;  // 2.1s sube al cielo + más frames antes de abrirse
    private static final int OPENING_TICKS = 28;    // 1.4s apertura y crecimiento hasta tamaño colosal
    private static final int COLLAPSE_TICKS = 44;   // 2.2s más impact frames antes de terminar + supernova

    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final List<DoomInstance> ACTIVE = new CopyOnWriteArrayList<>();

    public static boolean hasActiveFor(UUID ownerId) {
        for (DoomInstance inst : ACTIVE) {
            if (inst.ownerUuid.equals(ownerId)) return true;
        }
        return false;
    }

    public static void spawn(ServerPlayer owner, ServerLevel level, Vec3 handPos, Vec3 skyPos) {
        int id = NEXT_ID.getAndIncrement();
        float maxRs = ModConfig.DOOM_FINAL_RS.get().floatValue();
        int suctionTicks = Math.max(40, (int) Math.round(ModConfig.DOOM_SUCTION_DURATION_SEC.get() * 20.0));
        DoomInstance inst = new DoomInstance(id, level, owner.getUUID(), owner.getId(), handPos, skyPos, maxRs, suctionTicks);
        ACTIVE.add(inst);
        sync(inst, false, false);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;

        Iterator<DoomInstance> it = ACTIVE.iterator();
        while (it.hasNext()) {
            DoomInstance inst = it.next();
            if (inst.level.getServer().overworld() == null) {
                ACTIVE.remove(inst);
                continue;
            }

            boolean impactTrigger = false;
            inst.phaseTick++;

            switch (inst.phase) {
                case PHASE_CHARGE -> {
                    inst.rs = 0.0f;
                    ServerPlayer owner = inst.level.getServer().getPlayerList().getPlayer(inst.ownerUuid);
                    if (owner != null && owner.isAlive() && owner.level() == inst.level) {
                        Vec3 eye = owner.getEyePosition();
                        Vec3 look = owner.getLookAngle().normalize();
                        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                        Vec3 right = look.cross(worldUp).normalize();
                        Vec3 up = right.cross(look).normalize();
                        double handSign = (owner.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
                        inst.pos = eye.add(look.scale(0.85)).add(right.scale(handSign * 0.34)).add(up.scale(-0.18));
                        inst.startPos = inst.pos;
                    }
                    if (inst.phaseTick >= CHARGE_TICKS) {
                        inst.phase = PHASE_FORMATION;
                        inst.phaseTick = 0;
                        impactTrigger = true;
                        inst.level.playSound(null, inst.pos.x, inst.pos.y, inst.pos.z,
                                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.2f, 0.55f);
                    }
                }
                case PHASE_FORMATION -> {
                    // Sube alto al cielo durante los primeros 20 ticks y ahí orbita con más frames previos
                    float launchT = Mth.clamp(inst.phaseTick / 20.0f, 0.0f, 1.0f);
                    float ease = 1.0f - (1.0f - launchT) * (1.0f - launchT);
                    inst.pos = inst.startPos.lerp(inst.skyPos, ease);
                    inst.rs = 0.35f + launchT * 0.45f;
                    if (inst.phaseTick == 22) {
                        impactTrigger = true;
                        inst.level.playSound(null, inst.pos.x, inst.pos.y, inst.pos.z,
                                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.6f, 0.40f);
                    }
                    if (inst.phaseTick >= FORMATION_TICKS) {
                        inst.pos = inst.skyPos;
                        inst.phase = PHASE_OPENING;
                        inst.phaseTick = 0;
                        impactTrigger = true;
                        inst.level.playSound(null, inst.pos.x, inst.pos.y, inst.pos.z,
                                SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 2.8f, 0.40f);
                    }
                }
                case PHASE_OPENING -> {
                    float t = Mth.clamp(inst.phaseTick / (float) OPENING_TICKS, 0.0f, 1.0f);
                    float ease = 1.0f - (1.0f - t) * (1.0f - t);
                    inst.rs = Mth.lerp(ease, 0.65f, inst.maxRs);
                    applySuctionAndDamage(inst, t * 0.65f);
                    if (inst.phaseTick >= OPENING_TICKS) {
                        inst.phase = PHASE_SUCTION;
                        inst.phaseTick = 0;
                        inst.rs = inst.maxRs;
                    }
                }
                case PHASE_SUCTION -> {
                    inst.rs = inst.maxRs;
                    applySuctionAndDamage(inst, 1.0f);
                    if (inst.phaseTick >= inst.suctionTicks) {
                        inst.phase = PHASE_COLLAPSE;
                        inst.phaseTick = 0;
                        impactTrigger = true;
                    }
                }
                case PHASE_COLLAPSE -> {
                    // Primeros 8 ticks = secuencia de Impact Frames antes del estallido final
                    if (inst.phaseTick == 8) {
                        impactTrigger = true;
                        triggerSupernova(inst);
                    }
                    inst.supernovaProgress = inst.phaseTick < 8
                            ? 0.0f
                            : Mth.clamp((inst.phaseTick - 8) / (float) (COLLAPSE_TICKS - 8), 0.0f, 1.0f);
                    if (inst.phaseTick >= COLLAPSE_TICKS) {
                        sync(inst, false, true);
                        ACTIVE.remove(inst);
                        continue;
                    }
                }
            }

            if (impactTrigger || inst.phase == PHASE_CHARGE || inst.phase == PHASE_FORMATION
                    || inst.phaseTick % 2 == 0 || inst.phase == PHASE_COLLAPSE) {
                sync(inst, impactTrigger, false);
            }
        }
    }

    private static void applySuctionAndDamage(DoomInstance inst, float powerFrac) {
        ServerLevel level = inst.level;
        Vec3 center = inst.pos;
        double pullRadius = ModConfig.DOOM_PULL_RADIUS.get() * (0.45 + 0.55 * powerFrac);
        AABB pullArea = AABB.ofSize(center, pullRadius * 2.0, pullRadius * 2.0, pullRadius * 2.0);

        List<Entity> entities = level.getEntities((Entity) null, pullArea,
                e -> e.isAlive() && !e.getUUID().equals(inst.ownerUuid));
        for (Entity entity : entities) {
            Vec3 diff = center.subtract(entity.position().add(0, entity.getBbHeight() * 0.4, 0));
            double dist = diff.length();
            if (dist > pullRadius) continue;

            double falloff = 1.0 - (dist / pullRadius);
            double strength = (1.15 + falloff * 3.10) * (0.55 + 0.45 * powerFrac);
            Vec3 pullVec = dist > 0.25 ? diff.normalize().scale(strength) : Vec3.ZERO;

            // Órbita lenta y majestuosa alrededor del agujero
            Vec3 swirl = new Vec3(-diff.z, 0.0, diff.x);
            if (swirl.lengthSqr() > 1e-4) {
                swirl = swirl.normalize().scale(strength * 0.045);
            }

            entity.setDeltaMovement(entity.getDeltaMovement().scale(0.80).add(pullVec).add(swirl));
            entity.hasImpulse = true;
            entity.fallDistance = 0.0f;

            // Desintegrar ítems y entidades no vivas absorbidas por el núcleo
            if (!(entity instanceof LivingEntity) && dist < Math.max(4.0, inst.rs * 1.4)) {
                entity.discard();
            }
        }

        // Daño continuo CADA TICK escalando hacia el centro en todo el rango (>= 76 bloques)
        double maxConsumeR = Math.max(72, ModConfig.DOOM_CONSUME_RADIUS.get());
        double dmgRadius = Math.max(inst.rs * 3.5, maxConsumeR * Math.max(0.45f, powerFrac));
        float baseDmg = ModConfig.DOOM_CORE_DAMAGE.get().floatValue() * Math.max(0.45f, powerFrac);
        AABB dmgArea = AABB.ofSize(center, dmgRadius * 2.0, dmgRadius * 2.0, dmgRadius * 2.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, dmgArea,
                e -> e.isAlive() && !e.getUUID().equals(inst.ownerUuid))) {
            double d = target.position().distanceTo(center);
            if (d > dmgRadius) continue;
            float scale = (float) (0.45 + 1.55 * (1.0 - d / dmgRadius));
            target.invulnerableTime = 0;
            MagicPractice.hit(level, inst.ownerUuid, target, level.damageSources().magic(), baseDmg * scale);
        }

        // Consumo masivo de bloques por barrido radial de terreno (sin perder intentos en el cielo vacío)
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            int consumeRadius = Math.max(12, (int) Math.ceil(maxConsumeR * Math.max(0.45f, powerFrac)));
            int maxBlocks = Math.max(120, Math.round(ModConfig.DOOM_MAX_BLOCKS_PER_TICK.get() * powerFrac));
            BlockPos cPos = BlockPos.containing(center);
            int minBuildY = level.getMinBuildHeight();
            int maxY = Math.min(level.getMaxBuildHeight() - 1, cPos.getY() + 18);
            int broken = 0;

            // Barrido radial progresivo desde el centro hacia fuera por columnas (X, Z)
            int maxCols = 220;
            for (int col = 0; col < maxCols && broken < maxBlocks; col++) {
                int r = inst.sweepRadius;
                double ang = inst.sweepAngle;
                int dx = (int) Math.round(Math.cos(ang) * r);
                int dz = (int) Math.round(Math.sin(ang) * r);

                inst.sweepAngle += (r <= 2) ? 1.1 : Math.max(0.05, 1.35 / r);
                if (inst.sweepAngle >= Math.PI * 2.0) {
                    inst.sweepAngle -= Math.PI * 2.0;
                    inst.sweepRadius++;
                    if (inst.sweepRadius > consumeRadius) {
                        inst.sweepRadius = 1;
                    }
                }

                if (dx * dx + dz * dz > consumeRadius * consumeRadius) continue;
                int wx = cPos.getX() + dx;
                int wz = cPos.getZ() + dz;
                int topY = Math.min(maxY, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, wx, wz));
                int bottomY = Math.max(minBuildY, cPos.getY() - consumeRadius - 24);
                BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos(wx, topY, wz);
                for (int y = topY; y >= bottomY && broken < maxBlocks; y--) {
                    mpos.setY(y);
                    BlockState st = level.getBlockState(mpos);
                    if (!st.isAir() && st.getDestroySpeed(level, mpos) >= 0) {
                        level.setBlock(mpos, Blocks.AIR.defaultBlockState(), 2);
                        broken++;
                    }
                }
            }
        }

        if (inst.phaseTick % 16 == 0) {
            level.playSound(null, center.x, center.y, center.z,
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2.4f, 0.30f);
        }
    }

    private static void triggerSupernova(DoomInstance inst) {
        ServerLevel level = inst.level;
        Vec3 center = inst.pos;
        double blastRadius = ModConfig.DOOM_SUPERNOVA_RADIUS.get();
        float blastDamage = ModConfig.DOOM_SUPERNOVA_DAMAGE.get().floatValue();

        AABB blastArea = AABB.ofSize(center, blastRadius * 2.0, blastRadius * 2.0, blastRadius * 2.0);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, blastArea,
                e -> e.isAlive() && !e.getUUID().equals(inst.ownerUuid))) {
            double dist = victim.position().distanceTo(center);
            if (dist > blastRadius) continue;
            float falloff = (float) Math.max(0.25, 1.0 - (dist / blastRadius));
            victim.invulnerableTime = 0;
            MagicPractice.hit(level, inst.ownerUuid, victim, level.damageSources().explosion(null, null), blastDamage * falloff);

            Vec3 away = victim.position().subtract(center);
            if (away.lengthSqr() < 0.01) away = new Vec3(0, 1, 0);
            away = away.normalize();
            double speed = 3.2 * falloff;
            victim.setDeltaMovement(away.x * speed, Math.max(0.9, away.y * speed + 0.8), away.z * speed);
            victim.hasImpulse = true;
        }

        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            int craterR = Math.min(96, Math.max(4, ModConfig.DOOM_SUPERNOVA_CRATER.get()));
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
        }

        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4.0f, 0.45f);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 3.6f, 0.40f);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 5, 2.5, 2.5, 2.5, 0);
    }

    private static void sync(DoomInstance inst, boolean impactTrigger, boolean remove) {
        SyncDoomPacket pkt = new SyncDoomPacket(
                inst.id, inst.ownerId, inst.phase, inst.phaseTick,
                inst.pos.x, inst.pos.y, inst.pos.z,
                inst.rs, inst.maxRs, inst.supernovaProgress,
                impactTrigger, remove
        );
        for (ServerPlayer player : inst.level.players()) {
            double dSq = player.position().distanceToSqr(inst.pos);
            if (dSq <= 256.0 * 256.0) {
                boolean allowImpact = impactTrigger && dSq <= 128.0 * 128.0;
                PacketDistributor.sendToPlayer(player, allowImpact ? pkt : new SyncDoomPacket(
                        pkt.id(), pkt.ownerId(), pkt.phase(), pkt.phaseTick(),
                        pkt.x(), pkt.y(), pkt.z(), pkt.rs(), pkt.maxRs(),
                        pkt.supernovaProgress(), false, pkt.remove()));
            }
        }
    }

    private static class DoomInstance {
        final int id;
        final ServerLevel level;
        final UUID ownerUuid;
        final int ownerId;
        Vec3 startPos;
        final Vec3 skyPos;
        Vec3 pos;
        final float maxRs;
        final int suctionTicks;
        byte phase = PHASE_CHARGE;
        int phaseTick = 0;
        float rs = 0.0f;
        float supernovaProgress = 0.0f;
        int sweepRadius = 1;
        double sweepAngle = 0.0;

        DoomInstance(int id, ServerLevel level, UUID ownerUuid, int ownerId, Vec3 handPos, Vec3 skyPos, float maxRs, int suctionTicks) {
            this.id = id;
            this.level = level;
            this.ownerUuid = ownerUuid;
            this.ownerId = ownerId;
            this.startPos = handPos;
            this.skyPos = skyPos;
            this.pos = handPos;
            this.maxRs = maxRs;
            this.suctionTicks = suctionTicks;
        }
    }
}
