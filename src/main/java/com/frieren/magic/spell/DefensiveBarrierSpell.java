package com.frieren.magic.spell;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.network.SyncBarrierPacket;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;

import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import net.minecraft.world.entity.LivingEntity;
import com.frieren.magic.entity.SpellCasterDummyEntity;
import com.frieren.magic.entity.ZoltraakProjectileEntity;
import net.minecraft.world.level.ClipContext;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Magia defensiva hexagonal concentrada de Frieren y Fern.
 * Se sostiene continuamente mientras el jugador mantenga pulsada la tecla [G].
 * No tiene coste pasivo por segundo: consume maná ÚNICAMENTE cuando bloquea
 * proyectiles o absorbe daño frontal.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class DefensiveBarrierSpell implements Spell {
    private static final Map<UUID, Long> CLIENT_HOLES = new ConcurrentHashMap<>();
    private static final Map<LivingEntity, Wear> WEAR = new java.util.WeakHashMap<>();
    private static final class Wear {
        // Fixed per cast of the shield so repeated hits exploit the same weak spots.
        final float[] weakness = new float[BarrierPlane.CELLS.size()];
        final float[] stress = new float[BarrierPlane.CELLS.size()];
        long holes;
        long cracks;
    }

    public static long broken(LivingEntity e) {
        if (e instanceof SpellCasterDummyEntity d) return d.holes();
        if (e.level().isClientSide) return CLIENT_HOLES.getOrDefault(e.getUUID(), 0L);
        Wear w = WEAR.get(e);
        return w == null ? 0 : w.holes;
    }

    public static void resetCells(LivingEntity e) {
        Wear wear = WEAR.remove(e);
        if (e instanceof SpellCasterDummyEntity dummy) dummy.setHoles(0);
        if (wear != null && wear.cracks != 0) syncFractures(e, 0);
    }

    private static void syncFractures(LivingEntity owner, long mask) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(owner,
                new com.frieren.magic.network.SyncFracturesPacket(owner.getUUID(), mask, false));
    }

    public static void notifyShatter(LivingEntity owner) {
        if (owner.level() instanceof ServerLevel) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(owner,
                    new com.frieren.magic.network.SyncFracturesPacket(owner.getUUID(), 0, true));
        }
    }

    // Already traced shots have passed the physical plane. Suppress only their
    // own secondary frontal reduction, never unrelated attacks on other cells.
    private static DamageSource tracedSource;
    private static LivingEntity tracedTarget;

    public static void tracedHit(net.minecraft.world.entity.Entity caster, LivingEntity target, DamageSource source, float damage) {
        DamageSource prior = tracedSource;
        LivingEntity previous = tracedTarget;
        tracedSource = source;
        tracedTarget = target;
        try { com.frieren.magic.mana.MagicPractice.hit(caster, target, source, damage); }
        finally { tracedSource = prior; tracedTarget = previous; }
    }

    private static boolean strain(LivingEntity e, BarrierPlane.Cell cell, float cost) {
        // Facets hold while the caster can sustain them. Do not bank past
        // damage and release it all on the first hit below the threshold.
        if (integrity(e) > .30f) return false;
        Wear w = WEAR.computeIfAbsent(e, key -> new Wear());
        if ((w.holes & cell.bit()) != 0) return false;
        w.stress[cell.index()] += cost;
        if (w.stress[cell.index()] >= 18f * .4f) w.cracks |= cell.bit();
        if (w.stress[cell.index()] < 18f) return false;
        w.holes |= cell.bit();
        if (e instanceof SpellCasterDummyEntity d) d.setHoles(w.holes);
        return true;
    }

    private static final float FRONTAL_DAMAGE_MULTIPLIER = 0.04f; // Reduce un 96% el daño entrante cuando está intacta
    private static final double BARRIER_DISTANCE = BarrierPlane.DISTANCE;
    private static final Map<UUID, Float> CLIENT_INTEGRITY = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> LAST_SENT = new ConcurrentHashMap<>();
    static final float PROJECTILE_BLOCK_MANA_COST = 1.2f; // Coste de maná por proyectil desviado (5x más resistente)

    private static final Map<UUID, Boolean> ACTIVE_BARRIERS = new ConcurrentHashMap<>();

    @Override
    public String getId() {
        return "defensive_barrier";
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("spell.frieren_magic.defensive_barrier");
    }

    @Override
    public float getManaCost() {
        return 0.0f; // No tiene coste de casteo inicial; solo consume al bloquear
    }

    @Override
    public int getMinChargeTicks() {
        return 0;
    }

    @Override
    public int getMaxChargeTicks() {
        return 0;
    }

    @Override
    public void cast(ServerPlayer player, Level level, int chargeTicks) {
        setBarrierActive(player, true);
    }

    public static boolean isBarrierActive(UUID playerId) {
        return ACTIVE_BARRIERS.getOrDefault(playerId, false);
    }

    public static void setClientBarrierActive(UUID id, boolean active, float integrity, long broken) {
        if (active && broken != 0) CLIENT_HOLES.put(id, broken);
        else CLIENT_HOLES.remove(id);
        if (active) CLIENT_INTEGRITY.put(id, integrity);
        else CLIENT_INTEGRITY.remove(id);
    }

    public static void clearClientBarriers() {
        CLIENT_INTEGRITY.clear();
        CLIENT_HOLES.clear();
    }

    public static boolean clientActive(UUID id) {
        return CLIENT_INTEGRITY.containsKey(id);
    }

    public static float integrity(LivingEntity e) {
        if (e instanceof SpellCasterDummyEntity d) return d.getBarrierIntegrity();
        if (e.level().isClientSide) return CLIENT_INTEGRITY.getOrDefault(e.getUUID(), 0f);
        ManaData mana = e.getData(ModAttachments.MANA);
        return Math.clamp(mana.getCurrentMana() / Math.max(1f, mana.getMaxMana()), 0f, 1f);
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            PacketDistributor.sendToPlayer(viewer, new SyncBarrierPacket(target.getUUID(),
                    isBarrierActive(target.getUUID()), integrity(target), broken(target)));
        }
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof LivingEntity owner) {
            Wear wear = WEAR.get(owner);
            if (owner instanceof ServerPlayer || owner instanceof SpellCasterDummyEntity) PacketDistributor.sendToPlayer(viewer,
                    new com.frieren.magic.network.SyncFracturesPacket(owner.getUUID(), wear == null ? 0 : wear.cracks, false));
        }
    }

    public static void notifyBarrierSpellHit(ServerLevel level, net.minecraft.world.entity.LivingEntity target,
                                             String spellKey, Vec3 incomingDir) {
        boolean active = false;
        float integrity = 1.0f;
        if (target instanceof ServerPlayer sp && isBarrierActive(sp.getUUID())) {
            active = true;
            ManaData mana = sp.getData(ModAttachments.MANA);
            integrity = mana.getMaxMana() > 0.0f ? Math.min(1.0f, mana.getCurrentMana() / mana.getMaxMana()) : 1.0f;
        } else if (target instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy && dummy.isDefensiveBarrierActive()) {
            active = true;
            integrity = dummy.getBarrierIntegrity();
        }
        if (!active) return;

        Vec3 normal = target.getLookAngle().normalize();
        Vec3 center = target.getEyePosition().add(normal.scale(BARRIER_DISTANCE));
        Vec3 outDir = (incomingDir != null && incomingDir.lengthSqr() > 1e-4) ? incomingDir.normalize() : normal;
        com.frieren.magic.network.ModNetworking.sendSpellVfx(
                level, "barrier_hit_" + spellKey, center, center.add(outDir), integrity, 11);
    }

    public static void setBarrierActive(ServerPlayer player, boolean active) {
        UUID playerId = player.getUUID();
        if (active) {
            ManaData mana = player.getData(ModAttachments.MANA);
            if (mana.getCurrentMana() < 2.0f) {
                player.displayClientMessage(Component.literal("§c[Maná insuficiente para proyectar la barrera]"), true);
                return;
            }

            boolean wasActive = isBarrierActive(playerId);
            ACTIVE_BARRIERS.put(playerId, true);

            if (!wasActive && player.level() instanceof ServerLevel serverLevel) {
                spawnHexagonBarrierParticles(serverLevel, player, true);
                serverLevel.playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.PLAYERS,
                        1.2f,
                        1.4f
                );
            }
        } else {
            if (isBarrierActive(playerId) && player.getData(ModAttachments.MANA).getCurrentMana() <= .001f) notifyShatter(player);
            ACTIVE_BARRIERS.remove(playerId);
            LAST_SENT.remove(playerId);
            resetCells(player);
        }

        // Sincronizar estado a todos los jugadores que rastrean a este jugador
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncBarrierPacket(playerId, active, integrity(player), broken(player)));
    }

    @SubscribeEvent
    public static void onPlayerTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        UUID playerId = player.getUUID();
        if (!isBarrierActive(playerId)) {
            return;
        }

        if (!player.isAlive()) {
            setBarrierActive(player, false);
            return;
        }

        float current = integrity(player);
        if (current <= 0) {
            setBarrierActive(player, false);
        } else if (Math.abs(current - LAST_SENT.getOrDefault(playerId, -1f)) >= .002f) {
            LAST_SENT.put(playerId, current);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncBarrierPacket(playerId, true, current, broken(player)));
        }
    }

    public static void absorb(ServerLevel level, BarrierPlane.Contact hit, String spell, float cost) {
        absorbWide(level, hit, spell, cost, "zoltraak_large".equals(spell)
                ? com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_HIT_RADIUS.get() : 0);
    }

    public static void absorbWide(ServerLevel level, BarrierPlane.Contact hit, String spell, float cost, double radius) {
        LivingEntity owner = hit.owner();
        if (!BarrierPlane.active(owner)) return;
        com.frieren.magic.network.ModNetworking.sendSpellVfx(level, "barrier_hit_" + spell,
                hit.point(), hit.point().subtract(hit.normal()), integrity(owner), 8);
        if (owner instanceof SpellCasterDummyEntity dummy && dummy.hasPermanentBarrier()) return;
        Wear before = WEAR.get(owner);
        long previousCracks = before == null ? 0 : before.cracks;
        boolean opened = false;
        if (radius > 0) {
            // Distribute wear across the footprint, with the rim failing first.
            // Charge the owner only once, regardless of the number of facets.
            var plane = BarrierPlane.of(owner, 1);
            Wear wear = WEAR.computeIfAbsent(owner, key -> new Wear());
            for (var cell : BarrierPlane.CELLS) {
                if (plane.presence(cell) <= .08f) continue;
                Vec3 nearest = plane.closestInFootprint(cell, hit.axisPoint(), hit.direction());
                if (hit.axisPoint().subtract(nearest).cross(hit.direction()).lengthSqr() > radius * radius) continue;
                double rim = Math.min(1, Math.hypot(cell.x() / 2.52, cell.y() / 2.05));
                int index = cell.index();
                if (wear.weakness[index] == 0) {
                    float roll = level.random.nextFloat();
                    wear.weakness[index] = roll < .13f ? .63f : .19f * roll;
                }
                // The exact centre remains a last support, with weaker neighbours
                // sometimes opening before the rest of the inner ring.
                double weak = wear.weakness[index] * (rim < .01 ? .4 : 1);
                opened |= strain(owner, cell, cost * (float)(.29 + .83 * rim * rim + weak));
            }
        } else {
            opened = strain(owner, hit.cell(), cost);
        }
        Wear after = WEAR.get(owner);
        if (after != null && after.cracks != previousCracks) syncFractures(owner, after.cracks);
        if (owner instanceof SpellCasterDummyEntity dummy) {
            dummy.consumeBarrierMana(cost);
        } else if (owner instanceof ServerPlayer player) {
            ManaData mana = player.getData(ModAttachments.MANA);
            mana.consumeMana(Math.min(cost, mana.getCurrentMana()));
            if (mana.getCurrentMana() <= .001f) {
                setBarrierActive(player, false);
            } else if (opened) {
                float current = integrity(player);
                LAST_SENT.put(player.getUUID(), current);
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                        new SyncBarrierPacket(player.getUUID(), true, current, broken(player)));
            }
            com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);
        }
    }

    @SubscribeEvent
    public static void intercept(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Projectile p) || !(p.level() instanceof ServerLevel level)
                || !p.isAlive() || p.getDeltaMovement().lengthSqr() < 1e-8 || p instanceof ZoltraakProjectileEntity) return;
        interceptStep(level, p);
    }

    public static boolean interceptStep(ServerLevel level, Projectile p) {
        Vec3 start = p.position(), velocity = p.getDeltaMovement();
        var hit = BarrierPlane.first(level, p.getOwner(), start, start.add(velocity), 1);
        if (hit == null) return false;
        var block = level.clip(new ClipContext(start, hit.point(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != net.minecraft.world.phys.HitResult.Type.MISS) return false;
        var box = p.getBoundingBox().expandTowards(hit.point().subtract(start)).inflate(.4);
        if (net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, p, start, hit.point(), box,
                e -> e != p.getOwner() && e.canBeHitByProjectile()) != null) return false;
        String spell = switch (p) {
            case ZoltraakProjectileEntity z -> z.isRapid() ? "zoltraak_rapid" : "zoltraak_single";
            case com.frieren.magic.entity.VollzanbelProjectileEntity ignored -> "vollzanbel";
            default -> "zoltraak_rapid";
        };
        absorb(level, hit, spell, PROJECTILE_BLOCK_MANA_COST);
        level.playSound(null, net.minecraft.core.BlockPos.containing(hit.point()), SoundEvents.SHIELD_BLOCK,
                SoundSource.PLAYERS, .85f, 1.4f);
        if (p instanceof ZoltraakProjectileEntity || p instanceof com.frieren.magic.entity.VollzanbelProjectileEntity) {
            p.setPos(hit.point());
            p.discard();
        } else {
            p.setPos(hit.point().add(hit.normal().scale(.02)));
            p.setDeltaMovement(velocity.subtract(hit.normal().scale(2 * velocity.dot(hit.normal()))));
            p.hasImpulse = true;
            p.hurtMarked = true;
        }
        return true;
    }

    private static boolean isSpellOrBlockableDamage(DamageSource source) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        String id = source.getMsgId();
        return "magic".equals(id) || "indirectMagic".equals(id)
                || "inFire".equals(id) || "onFire".equals(id)
                || "lightningBolt".equals(id) || id.startsWith("explosion")
                || "fallingBlock".equals(id) || "sonicBoom".equals(id);
    }

    private static float computeDegradedMultiplier(float baseMultiplier, float manaRatio) {
        float clamped = Math.max(0.0f, Math.min(1.0f, manaRatio));
        // Conforme baja el maná del lanzador, la defensa empeora y deja pasar cada vez más daño (hasta 85% antes de romperse)
        float wear = 1.0f - clamped;
        return baseMultiplier + (0.85f - baseMultiplier) * (wear * wear * 0.65f + wear * 0.35f);
    }

    @SubscribeEvent
    public static void onLivingDamagePre(LivingDamageEvent.Pre event) {
        if (event.getSource() == tracedSource && event.getEntity() == tracedTarget) return;
        if (event.getEntity() instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy
                && dummy.isDefensiveBarrierActive()) {
            DamageSource source = event.getSource();
            Vec3 sourcePos = source.getSourcePosition();
            if (sourcePos == null && source.getEntity() != null) {
                sourcePos = source.getEntity().position();
            }
            Vec3 look = dummy.getLookAngle().normalize();
            boolean shouldBlock = false;
            if (sourcePos != null) {
                Vec3 toSource = sourcePos.subtract(dummy.getEyePosition());
                shouldBlock = toSource.lengthSqr() >= 1.0E-4 && look.dot(toSource.normalize()) > 0.1;
            } else {
                shouldBlock = isSpellOrBlockableDamage(source);
            }
            if (shouldBlock) {
                float incoming = event.getNewDamage();
                float integrity = dummy.getBarrierIntegrity();
                float mult = computeDegradedMultiplier(FRONTAL_DAMAGE_MULTIPLIER, integrity);
                float blocked = incoming * (1.0f - mult);
                event.setNewDamage(incoming * mult);
                dummy.consumeBarrierMana(Math.max(0.3f, blocked * 0.18f));
                if (dummy.level() instanceof ServerLevel sl) {
                    sl.playSound(null, dummy.getX(), dummy.getY(), dummy.getZ(),
                            SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.1f, 1.25f + integrity * 0.2f);
                }
            }
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!isBarrierActive(player.getUUID())) {
            return;
        }

        DamageSource source = event.getSource();
        Vec3 sourcePos = source.getSourcePosition();
        if (sourcePos == null && source.getEntity() != null) {
            sourcePos = source.getEntity().position();
        }

        Vec3 look = player.getLookAngle().normalize();
        var profile = player.getData(ModAttachments.PROFILE);
        boolean isMastery3 = profile.getSpellMasteryLevel("defensive_barrier") >= 3;

        boolean canBlock;
        if (sourcePos != null) {
            Vec3 toSource = sourcePos.subtract(player.getEyePosition());
            if (toSource.lengthSqr() < 1.0E-4) return;
            canBlock = isMastery3 || look.dot(toSource.normalize()) > 0.1;
        } else {
            canBlock = isSpellOrBlockableDamage(source);
        }

        if (canBlock) {
            ManaData mana = player.getData(ModAttachments.MANA);
            float manaRatio = mana.getMaxMana() > 0.0f ? (mana.getCurrentMana() / mana.getMaxMana()) : 0.0f;
            float incoming = event.getNewDamage();
            float baseMult = isMastery3 ? 0.05f : FRONTAL_DAMAGE_MULTIPLIER;
            float multiplier = computeDegradedMultiplier(baseMult, manaRatio);
            float blockedDamage = incoming * (1.0f - multiplier);

            // Coste de maná proporcional al daño absorbido (5x más resistente)
            float manaCost = blockedDamage * 0.20f;

            if (player.level() instanceof ServerLevel serverLevel) {
                if (mana.getCurrentMana() >= manaCost) {
                    mana.consumeMana(manaCost);
                    event.setNewDamage(incoming * multiplier);
                    com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);

                    spawnHexagonBarrierParticles(serverLevel, player, true);
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.2f, 1.35f);
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.0f, 1.5f);
                } else {
                    // Maná insuficiente: absorbe lo que le queda de maná y se rompe la barrera
                    float availableMana = mana.getCurrentMana();
                    float ratio = availableMana / Math.max(0.1f, manaCost);
                    float reducedDamage = blockedDamage * ratio;

                    event.setNewDamage(incoming - reducedDamage);
                    mana.consumeMana(availableMana);
                    setBarrierActive(player, false);
                    com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);

                    serverLevel.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.5f, 0.8f);
                    serverLevel.playSound(null, player.blockPosition(), SoundEvents.ANVIL_BREAK, SoundSource.PLAYERS, 0.8f, 1.5f);
                    player.displayClientMessage(Component.literal("§c[¡Tu barrera mágica no resistió el impacto y se ha quebrado!]"), true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
        ACTIVE_BARRIERS.remove(event.getEntity().getUUID());
        resetCells(event.getEntity());
    }

    private static void spawnHexagonBarrierParticles(ServerLevel serverLevel, ServerPlayer player, boolean burst) {
        Vec3 look = player.getLookAngle().normalize();
        Vec3 center = player.getEyePosition().add(look.scale(BARRIER_DISTANCE));

        serverLevel.sendParticles(
                ParticleTypes.GLOW,
                center.x, center.y, center.z,
                burst ? 8 : 2, 0.15, 0.15, 0.15, 0.01
        );
    }
}
