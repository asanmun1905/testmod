package com.frieren.magic.aondor;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.network.DrawAonPacket;
import com.frieren.magic.network.SyncAonStrokesPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Autoridad en servidor para borradores de AonDor:
 * valida plano, límites de puntos/trazos, cadencia, expiración por inactividad
 * y difunde trazos/fallos a jugadores cercanos.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class AonServerManager {

    private static final Map<UUID, ServerDraft> DRAFTS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_ACTIVATION_MS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_SYNC_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, AonRecognizer.RecognitionResult> LAST_RESULTS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<String>> QUEUED_MODIFIERS = new ConcurrentHashMap<>();
    private static final java.util.List<ArmedAon> ARMED_AONS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static float computeAvgWidth(List<AonStroke> strokes) {
        if (strokes == null || strokes.isEmpty()) return 2.0f;
        float sum = 0.0f;
        for (AonStroke s : strokes) sum += s.getWidthLevel();
        return sum / strokes.size();
    }

    public static AonRecognizer.RecognitionResult getLastResult(UUID playerId) {
        return LAST_RESULTS.get(playerId);
    }

    public static void handleDrawPacket(ServerPlayer player, DrawAonPacket pkt) {
        if (!player.isAlive() || !(player.level() instanceof ServerLevel level)) {
            return;
        }

        UUID uuid = player.getUUID();
        if (pkt.action() == DrawAonPacket.ACTION_CANCEL) {
            QUEUED_MODIFIERS.remove(uuid);
            ServerDraft removed = DRAFTS.remove(uuid);
            if (removed != null) {
                broadcast(removed, SyncAonStrokesPacket.STATE_REMOVE, true);
            }
            return;
        }

        AonPlane plane = pkt.plane();
        if (!validatePlane(player, level, plane)) {
            return;
        }

        if (pkt.action() == DrawAonPacket.ACTION_QUEUE_MODIFIER) {
            List<AonStroke> sanitized = sanitizeStrokes(pkt.strokes(), plane);
            if (sanitized.isEmpty()) return;
            AonRecognizer.RecognitionResult res = AonRecognizer.recognize(sanitized, AonGameRules.isEasyMode(level));
            if (res.template() != null && res.status() == AonRecognizer.Status.SUCCESS) {
                List<String> list = QUEUED_MODIFIERS.computeIfAbsent(uuid, k -> new ArrayList<>());
                if (list.size() < 2) {
                    list.add(res.template().id());
                    level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.6f);
                    player.displayClientMessage(Component.literal(
                            "§6[AonDor] §dModificador encadenado: §e" + res.template().id()
                                    + " §7(" + res.template().gloss() + ") | Dibuja el Aon principal."), true);
                }
            } else {
                player.displayClientMessage(Component.literal(
                        "§7[AonDor] Modificador no reconocido."), true);
            }
            return;
        }

        long gameTick = level.getGameTime();
        if (pkt.action() == DrawAonPacket.ACTION_SYNC_LIVE) {
            long prevTick = LAST_SYNC_TICK.getOrDefault(uuid, -100L);
            if (gameTick - prevTick < 2L) {
                return; // Límite de cadencia de sincronización en vivo
            }
            LAST_SYNC_TICK.put(uuid, gameTick);

            List<AonStroke> sanitized = sanitizeStrokes(pkt.strokes(), plane);
            ServerDraft draft = new ServerDraft(level, uuid, plane, sanitized, gameTick);
            DRAFTS.put(uuid, draft);
            if (ModConfig.AONDOR_SYNC_LIVE_STROKES.get()) {
                broadcast(draft, SyncAonStrokesPacket.STATE_DRAWING, false);
            }
            return;
        }

        if (pkt.action() == DrawAonPacket.ACTION_ACTIVATE || pkt.action() == DrawAonPacket.ACTION_ARM) {
            boolean armMode = pkt.action() == DrawAonPacket.ACTION_ARM;
            long now = System.currentTimeMillis();
            double maxPerSec = Math.max(0.25, ModConfig.AONDOR_MAX_ACTIVATIONS_PER_SEC.get());
            long minIntervalMs = Math.round(1000.0 / maxPerSec);
            long lastAct = LAST_ACTIVATION_MS.getOrDefault(uuid, 0L);
            if (now - lastAct < minIntervalMs) {
                return;
            }
            LAST_ACTIVATION_MS.put(uuid, now);

            List<AonStroke> sanitized = sanitizeStrokes(pkt.strokes(), plane);
            if (sanitized.isEmpty()) {
                DRAFTS.remove(uuid);
                return;
            }

            ServerDraft draft = new ServerDraft(level, uuid, plane, sanitized, gameTick);
            DRAFTS.remove(uuid);

            AonRecognizer.RecognitionResult res = AonRecognizer.recognize(sanitized, AonGameRules.isEasyMode(level));
            LAST_RESULTS.put(uuid, res);
            float avgWidth = computeAvgWidth(sanitized);

            switch (res.status()) {
                case SUCCESS -> {
                    AonKnowledgeData kd = player.getData(com.frieren.magic.registry.ModAttachments.AON_KNOWLEDGE);
                    if (ModConfig.AONDOR_REQUIRE_LEARNED.get()
                            && !player.isCreative()
                            && !AonGameRules.isDebugMode()
                            && !kd.hasLearned(res.template())) {
                        broadcast(draft, SyncAonStrokesPacket.STATE_FIZZLE_FAIL, true);
                        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 0.55f);
                        player.displayClientMessage(Component.literal(
                                "§c[AonDor] Aún no has aprendido el Aon §e" + res.template().id() + "§c."), true);
                        return;
                    }
                    boolean newlyRecorded = kd.learn(res.template().id());
                    int leveledUp = kd.recordManualDraw(res.template().id());
                    com.frieren.magic.network.ModNetworking.syncAonMastery(player);
                    List<String> mods = QUEUED_MODIFIERS.remove(uuid);
                    if (mods == null) mods = List.of();

                    awardAdvancement(player, "aondor_root", "cast_aon");
                    if (!mods.isEmpty()) {
                        awardAdvancement(player, "aondor_combined", "combined_aon");
                    }
                    if (leveledUp >= AonKnowledgeData.MAX_MASTERY
                            || kd.getMasteryLevel(res.template().id()) >= AonKnowledgeData.MAX_MASTERY) {
                        awardAdvancement(player, "aondor_master", "master_aon");
                    }

                    if (armMode) {
                        UUID trapId = UUID.randomUUID();
                        ArmedAon armed = new ArmedAon(trapId, uuid, level, plane, sanitized, res, avgWidth, mods, gameTick);
                        ARMED_AONS.add(armed);
                        broadcastArmed(armed, SyncAonStrokesPacket.STATE_DRAWING);
                        level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 1.4f);
                        player.displayClientMessage(Component.literal(String.format(
                                "§6[AonDor] §bRuna fijada: §e%s%s §7(se activará al contacto durante 60s)",
                                res.template().id(), mods.isEmpty() ? "" : " §d+" + mods)), true);
                        return;
                    }

                    broadcast(draft, SyncAonStrokesPacket.STATE_REMOVE, true);
                    AonEffectExecutor.execute(player, level, plane, res, false, avgWidth, mods);
                    String modSuffix = mods.isEmpty() ? "" : (" §d+" + mods);
                    if (leveledUp > 0) {
                        player.displayClientMessage(Component.literal(String.format(
                                "§6[AonDor] §b¡Maestría de §e%s §bsubida a Nivel %d/5! §7(Punt: %.2f)",
                                res.template().id(), leveledUp, res.score())), true);
                    } else if (newlyRecorded) {
                        player.displayClientMessage(Component.literal(String.format(
                                "§6[AonDor] §a¡Nuevo Aon dominado: %s%s §7(%s)§a! | Punt: §f%.2f",
                                res.template().id(), modSuffix, res.template().gloss(), res.score())), true);
                    } else {
                        player.displayClientMessage(Component.literal(String.format(
                                "§6[AonDor] §a%s%s §7(%s) | Punt: §f%.2f §7| Rot: §f%.0f° §7| Tam: §f%.2fb",
                                res.template().id(), modSuffix, res.template().gloss(), res.score(), res.rotationDeg(), res.sizeBlocks())), true);
                    }
                }
                case PARTIAL_NO_CHASM -> {
                    broadcast(draft, SyncAonStrokesPacket.STATE_FIZZLE_FAIL, true);
                    AonEffectExecutor.execute(player, level, plane, res, true, avgWidth);
                    player.displayClientMessage(Component.literal(String.format(
                            "§e[AonDor] §cCasi funcional (%s, %.2f): falta la Línea del Abismo.",
                            res.template().id(), res.score())), true);
                }
                case PARTIAL_LOW_SCORE -> {
                    broadcast(draft, SyncAonStrokesPacket.STATE_FIZZLE_FAIL, true);
                    AonEffectExecutor.execute(player, level, plane, res, true, avgWidth);
                    player.displayClientMessage(Component.literal(String.format(
                            "§e[AonDor] §6Fallo parcial (%s, %.2f): se interrumpe por falta de caudal.",
                            res.template().id(), res.score())), true);
                }
                case NO_MATCH -> {
                    broadcast(draft, SyncAonStrokesPacket.STATE_FIZZLE_FAIL, true);
                    level.playSound(null, plane.origin().x, plane.origin().y, plane.origin().z,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75f, 0.65f);
                    player.displayClientMessage(Component.literal(String.format(
                            "§7[AonDor] Forma no reconocida (mejor: %.2f). Destella y se apaga.", res.score())), true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!ARMED_AONS.isEmpty()) {
            for (ArmedAon armed : ARMED_AONS) {
                long age = armed.level.getGameTime() - armed.createdTick;
                if (age >= 1200) {
                    ARMED_AONS.remove(armed);
                    broadcastArmed(armed, SyncAonStrokesPacket.STATE_FIZZLE_FAIL);
                    continue;
                }
                if (age < 30 || age % 3 != 0) continue;
                var box = net.minecraft.world.phys.AABB.ofSize(armed.plane.origin(), 2.5, 2.5, 2.5);
                var hits = armed.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                        e -> e.isAlive() && (!e.getUUID().equals(armed.ownerId) || age > 60));
                if (!hits.isEmpty()) {
                    ServerPlayer owner = armed.level.getServer().getPlayerList().getPlayer(armed.ownerId);
                    ARMED_AONS.remove(armed);
                    broadcastArmed(armed, SyncAonStrokesPacket.STATE_REMOVE);
                    if (owner != null) {
                        AonEffectExecutor.execute(owner, armed.level, armed.plane, armed.res, false, armed.avgWidth, armed.modifiers);
                    }
                }
            }
        }

        if (DRAFTS.isEmpty()) return;

        int dissipateTicks = Math.max(40, (int) Math.round(ModConfig.AONDOR_DISSIPATE_SEC.get() * 20.0));
        Iterator<Map.Entry<UUID, ServerDraft>> it = DRAFTS.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            ServerDraft draft = entry.getValue();
            if (draft.level.getServer().overworld() == null) {
                it.remove();
                continue;
            }
            ServerPlayer owner = draft.level.getServer().getPlayerList().getPlayer(draft.ownerId);
            long nowTick = draft.level.getGameTime();
            boolean invalidOwner = owner == null || !owner.isAlive() || owner.level() != draft.level
                    || owner.getEyePosition().distanceToSqr(draft.plane.origin()) > 64.0;
            boolean expired = AonGameRules.isInactivityEnabled(draft.level)
                    && (nowTick - draft.lastActivityTick) >= dissipateTicks;

            if (invalidOwner || expired) {
                it.remove();
                broadcast(draft, SyncAonStrokesPacket.STATE_FIZZLE_FAIL, true);
                if (expired && owner != null && owner.isAlive()) {
                    draft.level.playSound(null, draft.plane.origin().x, draft.plane.origin().y, draft.plane.origin().z,
                            SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.45f, 1.35f);
                    owner.displayClientMessage(Component.literal("§7[AonDor] El trazado se ha disipado por inactividad."), true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID uuid = event.getEntity().getUUID();
        QUEUED_MODIFIERS.remove(uuid);
        ServerDraft removed = DRAFTS.remove(uuid);
        LAST_ACTIVATION_MS.remove(uuid);
        LAST_SYNC_TICK.remove(uuid);
        if (removed != null) {
            broadcast(removed, SyncAonStrokesPacket.STATE_REMOVE, true);
        }
    }

    private static boolean validatePlane(ServerPlayer player, ServerLevel level, AonPlane plane) {
        if (plane == null) return false;
        Vec3 o = plane.origin();
        if (!Double.isFinite(o.x) || !Double.isFinite(o.y) || !Double.isFinite(o.z)) return false;
        if (player.getEyePosition().distanceToSqr(o) > 36.0) return false; // Máx 6 bloques de distancia
        if (plane.normal().lengthSqr() < 0.5 || plane.uAxis().lengthSqr() < 0.5 || plane.vAxis().lengthSqr() < 0.5) {
            return false;
        }
        if (plane.onBlock()) {
            if (player.getEyePosition().distanceToSqr(Vec3.atCenterOf(plane.blockPos())) > 42.0) return false;
            if (level.isEmptyBlock(plane.blockPos())) return false;
        }
        return true;
    }

    private static List<AonStroke> sanitizeStrokes(List<AonStroke> raw, AonPlane plane) {
        int maxStrokes = ModConfig.AONDOR_MAX_STROKES.get();
        int maxPts = ModConfig.AONDOR_MAX_POINTS_PER_STROKE.get();
        float maxExt = Math.min(3.0f, Math.max(1.0f, plane.maxHalfExtent()));

        List<AonStroke> out = new ArrayList<>();
        int count = Math.min(maxStrokes, raw.size());
        for (int i = 0; i < count; i++) {
            AonStroke src = raw.get(i);
            List<AonStroke.Pt> pts = src.getPoints();
            if (pts.size() < 2) continue;
            int pc = Math.min(maxPts, pts.size());
            List<AonStroke.Pt> cleanPts = new ArrayList<>(pc);
            for (int j = 0; j < pc; j++) {
                AonStroke.Pt pt = pts.get(j);
                if (!Float.isFinite(pt.u()) || !Float.isFinite(pt.v())) continue;
                float u = Math.max(-maxExt, Math.min(maxExt, pt.u()));
                float v = Math.max(-maxExt, Math.min(maxExt, pt.v()));
                cleanPts.add(new AonStroke.Pt(u, v));
            }
            if (cleanPts.size() >= 2) {
                out.add(new AonStroke(cleanPts, src.getWidthLevel()));
            }
        }
        return out;
    }

    private static void broadcast(ServerDraft draft, byte state, boolean includeOwner) {
        double radius = ModConfig.AONDOR_VISIBILITY_RADIUS.get();
        double maxDistSq = radius * radius;
        SyncAonStrokesPacket pkt = new SyncAonStrokesPacket(draft.ownerId, state, draft.plane, draft.strokes);
        for (ServerPlayer sp : draft.level.players()) {
            boolean isOwner = sp.getUUID().equals(draft.ownerId);
            if (isOwner && !includeOwner) continue;
            if (!isOwner && radius <= 0.1) continue;
            if (isOwner || sp.position().distanceToSqr(draft.plane.origin()) <= maxDistSq) {
                PacketDistributor.sendToPlayer(sp, pkt);
            }
        }
    }

    private static void awardAdvancement(ServerPlayer player, String path, String criterion) {
        var server = player.getServer();
        if (server == null) return;
        var adv = server.getAdvancements().get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, path));
        if (adv != null) {
            player.getAdvancements().award(adv, criterion);
        }
    }

    private static void broadcastArmed(ArmedAon armed, byte state) {
        double radius = ModConfig.AONDOR_VISIBILITY_RADIUS.get();
        double maxDistSq = Math.max(256.0, radius * radius);
        SyncAonStrokesPacket pkt = new SyncAonStrokesPacket(armed.trapId, state, armed.plane, armed.strokes);
        for (ServerPlayer sp : armed.level.players()) {
            if (sp.position().distanceToSqr(armed.plane.origin()) <= maxDistSq) {
                PacketDistributor.sendToPlayer(sp, pkt);
            }
        }
    }

    private record ArmedAon(
            UUID trapId,
            UUID ownerId,
            ServerLevel level,
            AonPlane plane,
            List<AonStroke> strokes,
            AonRecognizer.RecognitionResult res,
            float avgWidth,
            List<String> modifiers,
            long createdTick
    ) {}

    private static class ServerDraft {
        final ServerLevel level;
        final UUID ownerId;
        final AonPlane plane;
        final List<AonStroke> strokes;
        final long lastActivityTick;

        ServerDraft(ServerLevel level, UUID ownerId, AonPlane plane, List<AonStroke> strokes, long lastActivityTick) {
            this.level = level;
            this.ownerId = ownerId;
            this.plane = plane;
            this.strokes = strokes;
            this.lastActivityTick = lastActivityTick;
        }
    }
}
