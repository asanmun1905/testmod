package com.frieren.magic.client;

import com.frieren.magic.client.gui.GrimoireStudyScreen;
import net.minecraft.client.Minecraft;

public class ClientAccess {
    public static void clearSpellEffects() {
        CLIENT_CATASTRAVIA.clear();
        CATASTRAVIA_SHATTER_START_MS.clear();
        CATASTRAVIA_SHATTER_POS.clear();
        CLIENT_NEEDLES.clear();
        NEEDLE_IMPACTS.clear();
        FOCUS_FLASH_UNTIL_MS.clear();
        CLIENT_WALDGOSE.clear();
        CLIENT_NEPHTEAR.clear();
        CLIENT_DOOM.clear();
    }

    public static void openGrimoireScreen(String spellId, boolean offHand, int studyTicks) {
        Minecraft.getInstance().setScreen(new GrimoireStudyScreen(spellId, offHand, studyTicks));
    }

    public static void syncGrimoireStudy(String spellId, int percent) {
        if (Minecraft.getInstance().screen instanceof GrimoireStudyScreen screen) {
            screen.updateStudy(spellId, percent);
        }
    }

    public static void openAonGrimoireScreen() {
        Minecraft.getInstance().setScreen(new com.frieren.magic.client.aondor.AonGrimoireScreen());
    }

    public static void openWizardMenuScreen() {
        Minecraft.getInstance().setScreen(new com.frieren.magic.client.gui.WizardMenuScreen());
    }

    public static void spawnSpellVfx(String spellId, double sx, double sy, double sz,
                                     double ex, double ey, double ez, float radius, int durationTicks) {
        com.frieren.magic.client.renderer.SpellEffectRenderer.addEffect(
                spellId, sx, sy, sz, ex, ey, ez, radius, durationTicks
        );
    }

    public static void openRaceSelectionScreen() {
        Minecraft.getInstance().setScreen(new com.frieren.magic.client.gui.RaceSelectionScreen());
    }

    public static void setSustainedCast(java.util.UUID playerId, String spellId, boolean active) {
        com.frieren.magic.client.renderer.SpellEffectRenderer.setSustainedCast(playerId, spellId, active);
    }

    public static void syncBlackHole(int id, double x, double y, double z, float rs, float supernovaProgress, boolean remove) {
        com.frieren.magic.client.renderer.SpellEffectRenderer.syncBlackHole(id, x, y, z, rs, supernovaProgress, remove);
    }

    private static final java.util.Map<Integer, com.frieren.magic.network.SyncCatastraviaPacket> CLIENT_CATASTRAVIA =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<Integer, Long> CATASTRAVIA_SHATTER_START_MS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<Integer, net.minecraft.world.phys.Vec3> CATASTRAVIA_SHATTER_POS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile long catastraviaEndFlashUntilMs = 0L;

    public static void syncCatastravia(com.frieren.magic.network.SyncCatastraviaPacket packet) {
        if (packet.remove()) {
            var removed = CLIENT_CATASTRAVIA.remove(packet.id());
            CATASTRAVIA_SHATTER_START_MS.remove(packet.id());
            CATASTRAVIA_SHATTER_POS.remove(packet.id());
            var mc = Minecraft.getInstance();
            if (removed != null && mc.player != null && removed.casterId() == mc.player.getId()
                    && removed.phase() >= 1) {
                catastraviaEndFlashUntilMs = System.currentTimeMillis() + 260L;
            }
        } else {
            CLIENT_CATASTRAVIA.put(packet.id(), packet);
            if (packet.barrierShattered() || packet.phase() == 3) {
                CATASTRAVIA_SHATTER_START_MS.putIfAbsent(packet.id(), System.currentTimeMillis());
                CATASTRAVIA_SHATTER_POS.putIfAbsent(packet.id(), new net.minecraft.world.phys.Vec3(packet.tx(), packet.ty(), packet.tz()));
            }
        }
    }

    /**
     * Devuelve el progreso [0..1] de la rotura de barrera hexagonal para una instancia de Catastravia,
     * o -1 si no ha ocurrido o ya finalizó.
     */
    public static float getCatastraviaShatterProgress(int id) {
        Long start = CATASTRAVIA_SHATTER_START_MS.get(id);
        if (start == null) return -1.0f;
        float elapsedSec = (System.currentTimeMillis() - start) / 1000.0f;
        if (elapsedSec > 1.05f) return -1.0f;
        float steppedSec = (float) (Math.floor(elapsedSec * 12.0f) / 12.0f);
        return Math.min(1.0f, steppedSec / 0.95f);
    }

    public static net.minecraft.world.phys.Vec3 getCatastraviaShatterPos(int id) {
        return CATASTRAVIA_SHATTER_POS.get(id);
    }

    public static float getCatastraviaEndFlashAlpha() {
        long rem = catastraviaEndFlashUntilMs - System.currentTimeMillis();
        if (rem <= 0L) return 0.0f;
        return Math.min(1.0f, rem / 260.0f);
    }

    public static java.util.Collection<com.frieren.magic.network.SyncCatastraviaPacket> getActiveCatastravia() {
        return CLIENT_CATASTRAVIA.values();
    }

    public static boolean hasActiveCatastravia() {
        return !CLIENT_CATASTRAVIA.isEmpty() || !CLIENT_NEEDLES.isEmpty() || !NEEDLE_IMPACTS.isEmpty();
    }

    public static class ClientNeedle {
        public final int castId;
        public final byte focusIndex;
        public final int targetEntityId;
        public final net.minecraft.world.phys.Vec3 origin;
        public final net.minecraft.world.phys.Vec3 midCtrl;
        public net.minecraft.world.phys.Vec3 aimEnd;
        public final float speed;
        public final double arcLen;
        public final int seed;
        public double curveT = 0.0;
        public net.minecraft.world.phys.Vec3 pos;
        public float age = 0.0f;
        public final float maxAge;

        public ClientNeedle(int castId, byte focusIndex, int targetEntityId,
                            net.minecraft.world.phys.Vec3 aimEnd,
                            net.minecraft.world.phys.Vec3 origin, net.minecraft.world.phys.Vec3 shotDir,
                            float speed, float maxAge, int seed) {
            this.castId = castId;
            this.focusIndex = focusIndex;
            this.targetEntityId = targetEntityId;
            this.origin = origin;
            this.aimEnd = aimEnd;
            this.midCtrl = com.frieren.magic.spell.CatastraviaManager.computeNeedleMidCtrl(origin, aimEnd, shotDir, seed);
            this.arcLen = Math.max(4.0, origin.distanceTo(this.midCtrl) + this.midCtrl.distanceTo(aimEnd));
            this.speed = speed;
            this.pos = origin;
            this.maxAge = maxAge;
            this.seed = seed;
        }
    }

    public static class NeedleImpact {
        public final net.minecraft.world.phys.Vec3 pos;
        public final int seed;
        public float age = 0.0f;
        public final float maxAge = 0.18f;

        public NeedleImpact(net.minecraft.world.phys.Vec3 pos, int seed) {
            this.pos = pos;
            this.seed = seed;
        }
    }

    private static final java.util.List<ClientNeedle> CLIENT_NEEDLES = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.List<NeedleImpact> NEEDLE_IMPACTS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final java.util.Map<Long, Long> FOCUS_FLASH_UNTIL_MS = new java.util.concurrent.ConcurrentHashMap<>();
    private static long lastNeedleUpdateNs = 0L;

    public static void onCatastraviaShots(com.frieren.magic.network.SyncCatastraviaShotsPacket packet) {
        String quality = com.frieren.magic.ModConfig.CATASTRAVIA_QUALITY.get();
        int maxNeedles = Math.max(5, com.frieren.magic.ModConfig.CATASTRAVIA_MAX_NEEDLES_PER_PLAYER.get());
        float speed = com.frieren.magic.ModConfig.CATASTRAVIA_NEEDLE_SPEED.get().floatValue();
        float lifeSec = com.frieren.magic.ModConfig.CATASTRAVIA_NEEDLE_LIFE_SEC.get().floatValue();
        long nowMs = System.currentTimeMillis();
        net.minecraft.world.phys.Vec3 aimPos = new net.minecraft.world.phys.Vec3(packet.tx(), packet.ty(), packet.tz());

        int idx = 0;
        for (var shot : packet.shots()) {
            idx++;
            // Calidad LOW/MEDIUM reduce la cadencia visual, sin afectar al daño del servidor
            if ("LOW".equalsIgnoreCase(quality) && (idx % 2 == 0)) continue;
            if ("MEDIUM".equalsIgnoreCase(quality) && (idx % 3 == 0)) continue;

            long focusKey = (((long) packet.castId()) << 8) | (shot.focusIndex() & 0xFFL);
            FOCUS_FLASH_UNTIL_MS.put(focusKey, nowMs + 100L); // ~2 ticks de flash en la estrella

            if (CLIENT_NEEDLES.size() >= maxNeedles * 2) break;
            net.minecraft.world.phys.Vec3 origin = new net.minecraft.world.phys.Vec3(shot.ox(), shot.oy(), shot.oz());
            net.minecraft.world.phys.Vec3 dir = new net.minecraft.world.phys.Vec3(shot.dx(), shot.dy(), shot.dz());
            if (dir.lengthSqr() < 1e-6) continue;
            dir = dir.normalize();

            CLIENT_NEEDLES.add(new ClientNeedle(
                    packet.castId(), shot.focusIndex(), packet.targetEntityId(), aimPos,
                    origin, dir, speed, lifeSec, shot.seed()
            ));
        }
    }

    public static float getFocusFlashFrac(int castId, int focusIndex) {
        long focusKey = (((long) castId) << 8) | (focusIndex & 0xFFL);
        Long until = FOCUS_FLASH_UNTIL_MS.get(focusKey);
        if (until == null) return 0.0f;
        long rem = until - System.currentTimeMillis();
        if (rem <= 0L) return 0.0f;
        return Math.min(1.0f, rem / 100.0f);
    }

    public static void updateClientNeedles(net.minecraft.client.multiplayer.ClientLevel level) {
        long nowNs = System.nanoTime();
        float dt = (lastNeedleUpdateNs == 0L) ? 0.016f : (nowNs - lastNeedleUpdateNs) / 1_000_000_000.0f;
        lastNeedleUpdateNs = nowNs;
        if (dt <= 0.0f || dt > 0.1f) dt = 0.016f;

        for (NeedleImpact imp : NEEDLE_IMPACTS) {
            imp.age += dt;
            if (imp.age >= imp.maxAge) {
                NEEDLE_IMPACTS.remove(imp);
            }
        }

        if (CLIENT_NEEDLES.isEmpty() || level == null) return;

        for (ClientNeedle n : CLIENT_NEEDLES) {
            n.age += dt;
            if (n.age >= n.maxAge) {
                CLIENT_NEEDLES.remove(n);
                continue;
            }

            // Guiado suave del punto final hacia el enemigo objetivo
            net.minecraft.world.entity.Entity targetEnt = n.targetEntityId >= 0 ? level.getEntity(n.targetEntityId) : null;
            if (targetEnt instanceof net.minecraft.world.entity.LivingEntity le && le.isAlive()) {
                n.aimEnd = n.aimEnd.lerp(le.getBoundingBox().getCenter(), Math.min(0.5f, dt * 8.0f));
            }

            double nextT = Math.min(1.15, n.curveT + (n.speed * dt) / n.arcLen);
            net.minecraft.world.phys.Vec3 nextPos = com.frieren.magic.spell.CatastraviaManager.evalQuadBezier(
                    n.origin, n.midCtrl, n.aimEnd, (float) Math.min(1.0, nextT));
            if (nextT > 1.0) {
                net.minecraft.world.phys.Vec3 endTan = n.aimEnd.subtract(n.midCtrl);
                if (endTan.lengthSqr() > 1e-4) {
                    nextPos = n.aimEnd.add(endTan.normalize().scale((nextT - 1.0) * n.arcLen));
                }
            }

            // Raycast local para chispas/destello de impacto exacto
            var blockHit = level.clip(new net.minecraft.world.level.ClipContext(
                    n.pos, nextPos,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                    Minecraft.getInstance().player));
            boolean hit = blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
            net.minecraft.world.phys.Vec3 hitPos = hit ? blockHit.getLocation() : nextPos;

            if (!hit) {
                var box = new net.minecraft.world.phys.AABB(n.pos, nextPos).inflate(0.55);
                for (var cand : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box)) {
                    var pkt = CLIENT_CATASTRAVIA.get(n.castId);
                    if (pkt != null && cand.getId() == pkt.casterId()) continue;
                    var opt = cand.getBoundingBox().inflate(0.45).clip(n.pos, nextPos);
                    if (opt.isPresent()) {
                        hit = true;
                        hitPos = opt.get();
                        break;
                    }
                }
            }

            var cast = CLIENT_CATASTRAVIA.get(n.castId);
            var barrier = com.frieren.magic.spell.BarrierPlane.first(level,
                    cast == null ? null : level.getEntity(cast.casterId()), n.pos, hitPos, 1);
            if (barrier != null) {
                hitPos = barrier.point();
                hit = true;
            }
            n.pos = hitPos;
            n.curveT = nextT;

            if (hit) {
                if (NEEDLE_IMPACTS.size() < 96) {
                    NEEDLE_IMPACTS.add(new NeedleImpact(hitPos, n.seed));
                }
                CLIENT_NEEDLES.remove(n);
            }
        }
    }

    public static java.util.List<ClientNeedle> getClientNeedles() {
        return CLIENT_NEEDLES;
    }

    public static java.util.List<NeedleImpact> getNeedleImpacts() {
        return NEEDLE_IMPACTS;
    }

    private static final java.util.Map<Integer, com.frieren.magic.network.SyncWaldgosePacket> CLIENT_WALDGOSE =
            new java.util.concurrent.ConcurrentHashMap<>();

    public static void syncWaldgose(com.frieren.magic.network.SyncWaldgosePacket packet) {
        if (packet.remove()) {
            CLIENT_WALDGOSE.remove(packet.id());
        } else {
            CLIENT_WALDGOSE.put(packet.id(), packet);
        }
    }

    public static java.util.Collection<com.frieren.magic.network.SyncWaldgosePacket> getActiveWaldgose() {
        return CLIENT_WALDGOSE.values();
    }

    public static boolean hasActiveWaldgose() {
        return !CLIENT_WALDGOSE.isEmpty();
    }

    public static boolean hasIgnitedWaldgose() {
        for (var p : CLIENT_WALDGOSE.values()) {
            if (p.ignited()) return true;
        }
        return false;
    }

    private static final java.util.Map<Integer, com.frieren.magic.network.SyncNephtearPacket> CLIENT_NEPHTEAR =
            new java.util.concurrent.ConcurrentHashMap<>();

    public static void syncNephtear(com.frieren.magic.network.SyncNephtearPacket packet) {
        if (packet.remove()) {
            CLIENT_NEPHTEAR.remove(packet.id());
        } else {
            CLIENT_NEPHTEAR.put(packet.id(), packet);
        }
    }

    public static java.util.Collection<com.frieren.magic.network.SyncNephtearPacket> getActiveNephtear() {
        return CLIENT_NEPHTEAR.values();
    }

    public static boolean hasActiveNephtear() {
        return !CLIENT_NEPHTEAR.isEmpty();
    }

    public static void setPlayerFlying(java.util.UUID playerId, boolean active) {
        ClientFlightHandler.setFlying(playerId, active);
    }

    public static class ClientDoomState {
        public com.frieren.magic.network.SyncDoomPacket pkt;
        public float prevRs;
        public float currRs;
        public net.minecraft.world.phys.Vec3 prevPos;
        public net.minecraft.world.phys.Vec3 currPos;
        public long lastUpdateMs;

        public ClientDoomState(com.frieren.magic.network.SyncDoomPacket pkt) {
            this.pkt = pkt;
            this.prevRs = pkt.rs();
            this.currRs = pkt.rs();
            this.prevPos = new net.minecraft.world.phys.Vec3(pkt.x(), pkt.y(), pkt.z());
            this.currPos = this.prevPos;
            this.lastUpdateMs = System.currentTimeMillis();
        }
    }

    private static final java.util.Map<Integer, ClientDoomState> CLIENT_DOOM =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile long impactFrameStartMs = 0L;
    private static volatile long impactFrameDurationMs = 240L;
    private static volatile long lastImpactTriggerMs = 0L;

    public static void syncDoom(com.frieren.magic.network.SyncDoomPacket pkt) {
        if (pkt.remove()) {
            CLIENT_DOOM.remove(pkt.id());
            return;
        }
        CLIENT_DOOM.compute(pkt.id(), (k, old) -> {
            if (old == null) return new ClientDoomState(pkt);
            old.prevRs = old.currRs;
            old.currRs = pkt.rs();
            old.prevPos = old.currPos;
            old.currPos = new net.minecraft.world.phys.Vec3(pkt.x(), pkt.y(), pkt.z());
            old.pkt = pkt;
            old.lastUpdateMs = System.currentTimeMillis();
            return old;
        });

        if (pkt.impactTrigger() && com.frieren.magic.ModConfig.DOOM_IMPACT_FRAMES_ENABLED.get()) {
            long now = System.currentTimeMillis();
            // Límite estricto: máximo 3 destellos por segundo (>= 334ms entre destellos)
            if (now - lastImpactTriggerMs >= 334L) {
                lastImpactTriggerMs = now;
                impactFrameStartMs = now;
                // Más fotogramas antes de convertirse en agujero negro (fase 2/3) y antes de terminar (fase 5)
                impactFrameDurationMs = (pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_COLLAPSE
                        || pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_FORMATION) ? 480L : 340L;
            }
        }
    }

    public static java.util.Collection<ClientDoomState> getActiveDooms() {
        return CLIENT_DOOM.values();
    }

    public static boolean hasActiveDoom() {
        return !CLIENT_DOOM.isEmpty();
    }

    /**
     * Devuelve el progreso [0..1] del Impact Frame activo (~12fps), o -1 si no está activo.
     */
    public static float getDoomImpactFrameFrac() {
        if (!com.frieren.magic.ModConfig.DOOM_IMPACT_FRAMES_ENABLED.get()) return -1.0f;
        long elapsed = System.currentTimeMillis() - impactFrameStartMs;
        long dur = impactFrameDurationMs;
        if (elapsed < 0L || elapsed > dur) return -1.0f;
        float steppedSec = (float) (Math.floor((elapsed / 1000.0f) * 12.0f) / 12.0f);
        return Math.min(1.0f, steppedSec / (dur / 1000.0f));
    }
}
