package com.frieren.magic.client.aondor;

import com.frieren.magic.aondor.AonPlane;
import com.frieren.magic.aondor.AonStroke;
import com.frieren.magic.network.SyncAonStrokesPacket;
import net.minecraft.client.Minecraft;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Almacena en el cliente los borradores visibles de otros jugadores y los efectos de destello/apagado (fizzle).
 */
public final class AonClientDrafts {

    public static final long FIZZLE_DURATION_MS = 750L;

    public static class RemoteDraft {
        public final UUID ownerId;
        public final AonPlane plane;
        public final List<AonStroke> strokes;
        public final boolean fizzling;
        public final long fizzleStartMs;

        public RemoteDraft(UUID ownerId, AonPlane plane, List<AonStroke> strokes, boolean fizzling) {
            this.ownerId = ownerId;
            this.plane = plane;
            this.strokes = strokes;
            this.fizzling = fizzling;
            this.fizzleStartMs = fizzling ? System.currentTimeMillis() : 0L;
        }
    }

    private static final Map<UUID, RemoteDraft> DRAFTS = new ConcurrentHashMap<>();
    private static final Map<Integer, com.frieren.magic.network.SyncAonEffectPacket> EFFECTS = new ConcurrentHashMap<>();

    private AonClientDrafts() {}

    public static void onEffectPacket(com.frieren.magic.network.SyncAonEffectPacket pkt) {
        if (pkt.remove()) {
            EFFECTS.remove(pkt.id());
        } else {
            EFFECTS.put(pkt.id(), pkt);
        }
    }

    public static Collection<com.frieren.magic.network.SyncAonEffectPacket> getActiveEffects() {
        return EFFECTS.values();
    }

    public static boolean hasActiveEffects() {
        return !EFFECTS.isEmpty();
    }

    public static void onSyncPacket(SyncAonStrokesPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        boolean isLocal = mc.player != null && mc.player.getUUID().equals(pkt.ownerId());

        if (pkt.state() == SyncAonStrokesPacket.STATE_REMOVE) {
            DRAFTS.remove(pkt.ownerId());
            return;
        }

        if (pkt.state() == SyncAonStrokesPacket.STATE_FIZZLE_FAIL) {
            if (isLocal && AonDrawSession.isActive()) {
                // Si el jugador tenía abierta la pantalla cuando expiró por inactividad, cerrarla limpiamente
                AonDrawSession.clear();
                if (mc.screen instanceof AonDrawScreen) {
                    mc.setScreen(null);
                }
            }
            DRAFTS.put(pkt.ownerId(), new RemoteDraft(pkt.ownerId(), pkt.plane(), pkt.strokes(), true));
            return;
        }

        if (!isLocal) {
            DRAFTS.put(pkt.ownerId(), new RemoteDraft(pkt.ownerId(), pkt.plane(), pkt.strokes(), false));
        }
    }

    public static void cleanupExpiredFizzles() {
        long now = System.currentTimeMillis();
        DRAFTS.values().removeIf(d -> d.fizzling && (now - d.fizzleStartMs) > FIZZLE_DURATION_MS);
    }

    public static Collection<RemoteDraft> getDrafts() {
        return DRAFTS.values();
    }

    public static boolean hasAnyRenderable() {
        return !DRAFTS.isEmpty();
    }
}
