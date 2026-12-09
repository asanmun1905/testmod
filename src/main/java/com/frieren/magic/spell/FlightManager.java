package com.frieren.magic.spell;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.item.StaffItem;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.mana.WizardProfileData;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.network.SyncFlightPacket;
import com.frieren.magic.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestiona el estado del vuelo mágico (sin usar vuelo creativo), coste moderado de maná
 * e inmunidad a daño de caída al aterrizar o quedarse sin maná.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class FlightManager {

    private static final Set<UUID> ACTIVE_FLIGHTS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> FALL_GRACE_UNTIL = new ConcurrentHashMap<>();

    public static boolean isFlying(UUID playerId) {
        return ACTIVE_FLIGHTS.contains(playerId);
    }

    public static boolean hasFallGrace(ServerPlayer player) {
        Long until = FALL_GRACE_UNTIL.get(player.getUUID());
        return until != null && player.level().getGameTime() < until;
    }

    public static void toggleFlight(ServerPlayer player) {
        UUID id = player.getUUID();
        if (ACTIVE_FLIGHTS.contains(id)) {
            setFlightActive(player, false, true);
            return;
        }

        WizardProfileData profile = player.getData(ModAttachments.PROFILE);
        boolean unlocked = profile.hasUnlockedSpell("flight")
                || profile.getRank().ordinal() >= WizardProfileData.MageRank.FIRST_CLASS.ordinal()
                || player.isCreative();
        if (!unlocked) {
            player.displayClientMessage(
                    Component.literal("§c[Magia de Vuelo] Requiere alcanzar §eMago de Primer Rango §c(8000 XP)."),
                    true);
            return;
        }

        ManaData mana = player.getData(ModAttachments.MANA);
        if (!player.isCreative() && mana.getCurrentMana() < 5.0f) {
            player.displayClientMessage(Component.literal("§c[Maná insuficiente para activar el vuelo]"), true);
            return;
        }

        setFlightActive(player, true, true);
    }

    public static void setFlightActive(ServerPlayer player, boolean active, boolean playEffects) {
        UUID id = player.getUUID();
        if (active) {
            ACTIVE_FLIGHTS.add(id);
            player.setNoGravity(true);
            player.fallDistance = 0.0f;
            if (playEffects) {
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.35f);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.9f, 1.4f);
            }
        } else {
            boolean wasFlying = ACTIVE_FLIGHTS.remove(id);
            player.setNoGravity(false);
            if (wasFlying) {
                FALL_GRACE_UNTIL.put(id, player.level().getGameTime() + 70L);
                if (playEffects) {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.8f, 1.2f);
                }
            }
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncFlightPacket(id, active));
    }

    @SubscribeEvent
    public static void onPlayerTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        UUID id = player.getUUID();
        if (hasFallGrace(player)) {
            player.fallDistance = 0.0f;
        } else {
            FALL_GRACE_UNTIL.remove(id);
        }

        if (!ACTIVE_FLIGHTS.contains(id)) return;

        if (!player.isAlive() || player.isSpectator()) {
            setFlightActive(player, false, false);
            return;
        }

        player.setNoGravity(true);
        player.fallDistance = 0.0f;

        if (!player.isCreative()) {
            ManaData mana = player.getData(ModAttachments.MANA);
            WizardProfileData profile = player.getData(ModAttachments.PROFILE);

            double speed = player.getDeltaMovement().length();
            float baseDrain = player.onGround() ? 0.12f : 0.48f;
            float speedDrain = (float) Math.min(0.75, speed * 0.62);
            float cost = (baseDrain + speedDrain)
                    * StaffItem.getHeldManaEfficiencyModifier(player)
                    * profile.getRace().getManaCostMultiplier();

            if (!mana.consumeMana(cost)) {
                setFlightActive(player, false, true);
                ModNetworking.syncManaToPlayer(player);
                player.displayClientMessage(Component.literal("§c[Maná agotado: Magia de Vuelo desactivada]"), true);
                return;
            }
        }

        if (player.tickCount % 20 == 0) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncFlightPacket(id, true));
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        ACTIVE_FLIGHTS.remove(id);
        FALL_GRACE_UNTIL.remove(id);
        event.getEntity().setNoGravity(false);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer tracker && event.getTarget() instanceof ServerPlayer target) {
            if (ACTIVE_FLIGHTS.contains(target.getUUID())) {
                PacketDistributor.sendToPlayer(tracker, new SyncFlightPacket(target.getUUID(), true));
            }
        }
    }
}
