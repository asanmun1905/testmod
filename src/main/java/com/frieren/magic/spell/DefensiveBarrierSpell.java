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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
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
    private static final float FRONTAL_DAMAGE_MULTIPLIER = 0.04f; // Reduce un 96% el daño entrante cuando está intacta
    private static final double BARRIER_DISTANCE = 1.65;
    private static final double BARRIER_RADIUS = 2.2;
    private static final float PROJECTILE_BLOCK_MANA_COST = 1.2f; // Coste de maná por proyectil desviado (5x más resistente)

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

    public static void setClientBarrierActive(UUID playerId, boolean active) {
        if (active) {
            ACTIVE_BARRIERS.put(playerId, true);
        } else {
            ACTIVE_BARRIERS.remove(playerId);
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
            ACTIVE_BARRIERS.remove(playerId);
        }

        // Sincronizar estado a todos los jugadores que rastrean a este jugador
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncBarrierPacket(playerId, active));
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

        ManaData mana = player.getData(ModAttachments.MANA);

        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        // Desviar proyectiles frente al jugador
        Vec3 look = player.getLookAngle().normalize();
        Vec3 barrierCenter = player.getEyePosition().add(look.scale(BARRIER_DISTANCE));
        AABB deflectBox = AABB.ofSize(barrierCenter, 4.4, 4.4, 4.4);

        List<Projectile> projectiles = serverLevel.getEntitiesOfClass(
                Projectile.class,
                deflectBox,
                p -> p.isAlive() && p.getOwner() != player
        );

        for (Projectile projectile : projectiles) {
            // Verificar si el proyectil está frente a la barrera
            Vec3 toProj = projectile.position().subtract(player.getEyePosition());
            if (look.dot(toProj.normalize()) < 0.2) {
                continue; // Proyectil viene por detrás
            }

            // Consumir maná ÚNICAMENTE al bloquear el proyectil
            if (mana.getCurrentMana() >= PROJECTILE_BLOCK_MANA_COST) {
                mana.consumeMana(PROJECTILE_BLOCK_MANA_COST);
                com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);

                // Desviar proyectil hacia afuera
                Vec3 pushDir = toProj.normalize().add(0, 0.2, 0);
                double speed = Math.max(1.0, projectile.getDeltaMovement().length() * 1.2);
                projectile.setDeltaMovement(pushDir.scale(speed));
                projectile.hasImpulse = true;
                projectile.hurtMarked = true;

                // Destellos personalizados según el tipo de proyectil + sonido de rebote
                if (projectile instanceof com.frieren.magic.entity.ZoltraakProjectileEntity zp) {
                    notifyBarrierSpellHit(serverLevel, player, zp.isRapid() ? "zoltraak_rapid" : "zoltraak_single", pushDir);
                } else {
                    notifyBarrierSpellHit(serverLevel, player, "zoltraak_rapid", pushDir);
                }
                serverLevel.playSound(null, projectile.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.2f, 1.4f);
                serverLevel.playSound(null, projectile.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.0f, 1.6f);
            } else {
                // El maná se agotó al recibir el impacto: la barrera se quiebra
                mana.consumeMana(mana.getCurrentMana());
                setBarrierActive(player, false);
                com.frieren.magic.network.ModNetworking.syncManaToPlayer(player);

                serverLevel.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.5f, 0.8f);
                serverLevel.playSound(null, player.blockPosition(), SoundEvents.ANVIL_BREAK, SoundSource.PLAYERS, 0.8f, 1.5f);
                player.displayClientMessage(Component.literal("§c[¡Tu barrera se ha quebrado por falta de maná!]"), true);
                break;
            }
        }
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
        ACTIVE_BARRIERS.remove(event.getEntity().getUUID());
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
