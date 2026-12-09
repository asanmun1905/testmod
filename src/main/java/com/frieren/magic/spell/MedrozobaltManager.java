package com.frieren.magic.spell;

import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.FrierenMagic;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Gestiona las ráfagas cortantes oscuras de Medrozobalt (múltiples cortes de vendaval cian).
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class MedrozobaltManager {

    private static final List<VortexStrike> ACTIVE = new CopyOnWriteArrayList<>();

    public static void spawnVortex(ServerPlayer caster, ServerLevel level, Vec3 pos, Vec3 dir) {
        ACTIVE.add(new VortexStrike(level, caster.getUUID(), pos, dir.normalize(), 24));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) return;

        Iterator<VortexStrike> it = ACTIVE.iterator();
        while (it.hasNext()) {
            VortexStrike s = it.next();
            if (s.level.getServer().overworld() == null) {
                ACTIVE.remove(s);
                continue;
            }

            if (s.ageTicks % 6 == 0) {
                applySlashWave(s);
            }

            if (s.ageTicks % 2 == 0) {
                s.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, s.pos.x, s.pos.y + 1.5, s.pos.z,
                        4, 2.2, 2.5, 2.2, 0.06);
                s.level.sendParticles(ParticleTypes.SQUID_INK, s.pos.x, s.pos.y + 1.8, s.pos.z,
                        5, 2.4, 2.8, 2.4, 0.05);
            }

            s.pos = s.pos.add(s.dir.scale(0.18));
            s.ageTicks++;
            s.lifeTicks--;
            if (s.lifeTicks <= 0) {
                ACTIVE.remove(s);
            }
        }
    }

    private static void applySlashWave(VortexStrike s) {
        double radius = 5.4;
        AABB box = new AABB(
                s.pos.x - radius, s.pos.y - 2.0, s.pos.z - radius,
                s.pos.x + radius, s.pos.y + 6.5, s.pos.z + radius
        );

        for (Projectile p : s.level.getEntitiesOfClass(Projectile.class, box, p -> p.isAlive())) {
            p.discard();
        }

        List<LivingEntity> targets = s.level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.getUUID().equals(s.ownerId));
        for (LivingEntity target : targets) {
            if (target.position().distanceTo(s.pos) <= radius + 1.8) {
                DefensiveBarrierSpell.notifyBarrierSpellHit(s.level, target, "medrozobalt", target.position().subtract(s.pos));
                MagicPractice.hit(s.level, s.ownerId, target, s.level.damageSources().magic(), 7.5f);
                target.invulnerableTime = 0;

                Vec3 diff = target.position().subtract(s.pos);
                Vec3 swirl = new Vec3(-diff.z, 0.25, diff.x);
                if (swirl.lengthSqr() > 1e-4) swirl = swirl.normalize().scale(0.65);
                target.setDeltaMovement(swirl.x, 0.35, swirl.z);
                target.hasImpulse = true;
            }
        }

        s.level.sendParticles(ParticleTypes.SWEEP_ATTACK, s.pos.x, s.pos.y + 1.4, s.pos.z,
                5, 2.2, 1.5, 2.2, 0.0);
        s.level.playSound(null, s.pos.x, s.pos.y + 1.5, s.pos.z,
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.6f, 0.72f);
    }

    private static class VortexStrike {
        final ServerLevel level;
        final UUID ownerId;
        Vec3 pos;
        final Vec3 dir;
        int ageTicks = 0;
        int lifeTicks;

        VortexStrike(ServerLevel level, UUID ownerId, Vec3 pos, Vec3 dir, int lifeTicks) {
            this.level = level;
            this.ownerId = ownerId;
            this.pos = pos;
            this.dir = dir;
            this.lifeTicks = lifeTicks;
        }
    }
}
