package com.frieren.magic.aondor;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.network.SyncAonEasyModePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * GameRule `aonEasyMode` para activar/desactivar en partida la guía fantasma y hacer opcional la Línea del Abismo.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public final class AonGameRules {

    public static GameRules.Key<GameRules.BooleanValue> RULE_AON_EASY_MODE;
    public static GameRules.Key<GameRules.BooleanValue> RULE_AON_INACTIVITY;
    private static volatile boolean debugModeEnabled = false;

    private AonGameRules() {}

    public static void register() {
        if (RULE_AON_EASY_MODE != null) return;
        RULE_AON_EASY_MODE = GameRules.register(
                "aonEasyMode",
                GameRules.Category.MISC,
                GameRules.BooleanValue.create(false, (server, value) -> {
                    SyncAonEasyModePacket pkt = new SyncAonEasyModePacket(value.get(), debugModeEnabled);
                    for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                        PacketDistributor.sendToPlayer(sp, pkt);
                    }
                })
        );
        if (RULE_AON_INACTIVITY == null) {
            RULE_AON_INACTIVITY = GameRules.register(
                    "aonInactivityDissipate",
                    GameRules.Category.MISC,
                    GameRules.BooleanValue.create(false)
            );
        }
    }

    public static boolean isInactivityEnabled(net.minecraft.server.level.ServerLevel level) {
        return RULE_AON_INACTIVITY != null && level.getGameRules().getBoolean(RULE_AON_INACTIVITY);
    }

    public static void setDebugMode(net.minecraft.server.MinecraftServer server, boolean enabled) {
        debugModeEnabled = enabled;
        boolean easy = RULE_AON_EASY_MODE != null && server.overworld().getGameRules().getBoolean(RULE_AON_EASY_MODE);
        SyncAonEasyModePacket pkt = new SyncAonEasyModePacket(easy, enabled);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(sp, pkt);
        }
    }

    public static boolean isDebugMode() {
        return debugModeEnabled;
    }

    public static boolean isEasyMode(net.minecraft.server.level.ServerLevel level) {
        if (ModConfig.AONDOR_EASY_MODE.get()) return true;
        return RULE_AON_EASY_MODE != null && level.getGameRules().getBoolean(RULE_AON_EASY_MODE);
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            if (RULE_AON_EASY_MODE != null) {
                boolean val = sp.serverLevel().getGameRules().getBoolean(RULE_AON_EASY_MODE);
                PacketDistributor.sendToPlayer(sp, new SyncAonEasyModePacket(val, debugModeEnabled));
            }
            com.frieren.magic.network.ModNetworking.syncAonMastery(sp);
        }
    }
}
