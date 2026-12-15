package com.frieren.magic.client.renderer;

import com.frieren.magic.spell.BeamTiming;
import com.frieren.magic.spell.BarrierPlane;

import com.frieren.magic.FrierenMagic;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Universal 3D procedural spell VFX renderer for all non-projectile / instant / AoE spells.
 * Listens to {@link RenderLevelStageEvent} and renders volumetric 3D geometry (lightning prisms,
 * spatial cleave crescents, tornado funnels, tectonic spikes, binding chains, light pillars, and mana domes).
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class SpellEffectRenderer {

    private static final ResourceLocation VFX_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/zoltraak_beam.png");

    private static final ResourceLocation WHITE_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static final ResourceLocation CATASTRAVIA_SPARK_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/catastravia_spark.png");

    private static final ResourceLocation CATASTRAVIA_CRESCENT_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/catastravia_crescent.png");

    private static final ResourceLocation CATASTRAVIA_SMOKE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/catastravia_smoke.png");

    private static final RenderType EMISSIVE_TYPE =
            RenderType.entityTranslucentEmissive(VFX_TEXTURE, false);

    private static final RenderType ADDITIVE_TYPE =
            RenderType.eyes(VFX_TEXTURE);

    private static final RenderType FLAT_DEBUG_TYPE =
            RenderType.entityTranslucentEmissive(WHITE_TEXTURE, false);

    private static final RenderType WHITE_ADDITIVE_TYPE =
            createNoCullAdditiveType("frieren_white_additive_nocull", WHITE_TEXTURE, false);

    public static RenderType getFlatDebugType() {
        return FLAT_DEBUG_TYPE;
    }

    public static RenderType getWhiteAdditiveType() {
        return WHITE_ADDITIVE_TYPE;
    }

    private static final RenderType CATASTRAVIA_SPARK_TYPE =
            createNoCullAdditiveType("frieren_catastravia_spark", CATASTRAVIA_SPARK_TEXTURE, true);

    private static final RenderType CATASTRAVIA_CRESCENT_TYPE =
            createNoCullAdditiveType("frieren_catastravia_crescent", CATASTRAVIA_CRESCENT_TEXTURE, true);

    private static final RenderType CATASTRAVIA_SMOKE_TYPE =
            RenderType.entityTranslucent(CATASTRAVIA_SMOKE_TEXTURE, false);

    // Runic ring type: uses the zoltraak circle texture with additive bloom and NO_CULL
    private static final RenderType RUNIC_RING_TYPE =
            createNoCullAdditiveType("frieren_runic_ring_nocull",
                    ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/zoltraak_circle.png"), false);

    private static int lastActiveLargeRings = 0;
    private static int lastCatastraviaFocusLayers = 0;

    private static RenderType createNoCullAdditiveType(String name, ResourceLocation texture, boolean smoothMipmap) {
        return RenderType.create(
                name,
                com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_EYES_SHADER)
                        .setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(texture, smoothMipmap, smoothMipmap))
                        .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.ADDITIVE_TRANSPARENCY)
                        .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
                        .setWriteMaskState(net.minecraft.client.renderer.RenderStateShard.COLOR_WRITE)
                        .setDepthTestState(net.minecraft.client.renderer.RenderStateShard.LEQUAL_DEPTH_TEST)
                        .createCompositeState(false)
        );
    }

    private static final List<ActiveVfx> ACTIVE_EFFECTS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, String> SUSTAINED_CASTS = new ConcurrentHashMap<>();
    private static final CastTimeline TIMELINE = new CastTimeline();
    private record BeamFrame(Vec3 start, Vec3 end) {}
    private static final Map<UUID, BeamFrame> LAST_BEAM = new ConcurrentHashMap<>();
    private static final Map<Integer, ClientBlackHole> CLIENT_BLACK_HOLES = new ConcurrentHashMap<>();
    private static float shakeIntensity = 0.0f;
    private static int shakeTicks = 0;
    private static float fovKick = 0.0f;

    public static void setSustainedCast(UUID playerId, String spellId, boolean active) {
        if (active) {
            String prev = SUSTAINED_CASTS.get(playerId);
            boolean isNew = !spellId.equals(prev);
            // Independent impacts and circles expire on their own, including those from other casters.
            SUSTAINED_CASTS.put(playerId, spellId);
            TIMELINE.refresh(playerId, isNew);
            if (isNew) LAST_BEAM.remove(playerId);
            if (isNew && "zoltraak_large".equals(spellId)) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null && mc.player.getUUID().equals(playerId)) {
                    if (com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_SCREEN_SHAKE.get()) {
                        triggerCameraShake(com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_SHAKE_INTENSITY.get().floatValue(), 10);
                    }
                    if (com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_FOV_KICK.get()) {
                        triggerFovKick(com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_FOV_KICK_DEGREES.get().floatValue());
                    }
                }
            }
        } else {
            String prev = SUSTAINED_CASTS.remove(playerId);
            TIMELINE.remove(playerId);
            BeamFrame frame = LAST_BEAM.remove(playerId);
            if ("zoltraak_large".equals(prev) && frame != null) {
                int ticks = Math.max(2, Math.round(com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RETRACT_SEC.get().floatValue() * 20));
                ACTIVE_EFFECTS.add(new ActiveVfx("zoltraak_large_retract", frame.start(), frame.end(),
                        1.0f, ticks, System.nanoTime()));
            }
        }
    }

    public static void syncBlackHole(int id, double x, double y, double z, float rs, float supernovaProgress, boolean remove) {
        if (remove) {
            CLIENT_BLACK_HOLES.remove(id);
        } else {
            CLIENT_BLACK_HOLES.put(id, new ClientBlackHole(x, y, z, rs, supernovaProgress));
            if (supernovaProgress > 0.0f && supernovaProgress < 0.1f) {
                triggerCameraShake(1.4f, 16);
            }
        }
    }

    public static boolean isSustaining(UUID playerId, String spellId) {
        return spellId.equals(SUSTAINED_CASTS.get(playerId));
    }

    public static String getSustainedSpell(UUID playerId) {
        return SUSTAINED_CASTS.get(playerId);
    }

    public static boolean isAnyPlayerSustaining(String spellId) {
        return SUSTAINED_CASTS.containsValue(spellId);
    }

    public static boolean hasActiveEffect(String spellId) {
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (spellId.equals(vfx.spellId)) return true;
        }
        return false;
    }

    public static List<float[]> getRapidZoltraakCircles(float partialTick) {
        List<float[]> circles = new java.util.ArrayList<>();
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!"zoltraak_rapid_circle".equals(vfx.spellId)) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            Vec3 dir = vfx.end.subtract(vfx.start);
            if (dir.lengthSqr() < 1e-6) dir = new Vec3(0, 0, 1);
            else dir = dir.normalize();
            circles.add(new float[]{
                    (float) vfx.start.x, (float) vfx.start.y, (float) vfx.start.z,
                    (float) dir.x, (float) dir.y, (float) dir.z,
                    vfx.radius, progress
            });
        }
        return circles;
    }

    public static boolean hasAnyActiveEffects() {
        if (!ACTIVE_EFFECTS.isEmpty() || !SUSTAINED_CASTS.isEmpty() || !CLIENT_BLACK_HOLES.isEmpty()
                || com.frieren.magic.client.ClientAccess.hasActiveCatastravia()
                || com.frieren.magic.client.ClientAccess.hasActiveDoom()
                || com.frieren.magic.client.ClientAccess.hasActiveWaldgose()
                || com.frieren.magic.client.ClientAccess.hasActiveNephtear()
                || com.frieren.magic.client.ClientFlightHandler.hasFlyingPlayers()
                || com.frieren.magic.client.aondor.AonDrawSession.hasStrokes()
                || com.frieren.magic.client.aondor.AonClientDrafts.hasAnyRenderable()
                || com.frieren.magic.client.aondor.AonClientDrafts.hasActiveEffects()) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof com.frieren.magic.entity.SpellCasterDummyEntity) return true;
            }
        }
        return false;
    }

    public record CasterEntry(net.minecraft.world.entity.LivingEntity entity, String spellId) {}

    public static List<CasterEntry> collectActiveCasters(net.minecraft.client.multiplayer.ClientLevel level) {
        List<CasterEntry> list = new java.util.ArrayList<>();
        for (Player player : level.players()) {
            String spellId = SUSTAINED_CASTS.get(player.getUUID());
            if (spellId != null && player.isUsingItem()) {
                list.add(new CasterEntry(player, spellId));
            }
        }
        for (var e : level.entitiesForRendering()) {
            if (e instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy && dummy.isAlive()) {
                list.add(new CasterEntry(dummy, dummy.getSpellId()));
            }
        }
        return list;
    }

    public static boolean isAnyCasterActive(String spellId) {
        if (isAnyPlayerSustaining(spellId)) return true;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy && spellId.equals(dummy.getSpellId())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns all active camera-relative Black Holes & Dooms {relX, relY, relZ, rs, fade, supernovaProgress, isDoom}
     * for screen-space raytracing.
     */
    public static List<float[]> getActiveBlackHoles(Vec3 camPos, float partialTick) {
        List<float[]> holes = new java.util.ArrayList<>();
        for (ClientBlackHole hole : CLIENT_BLACK_HOLES.values()) {
            Vec3 rel = new Vec3(hole.x, hole.y, hole.z).subtract(camPos);
            holes.add(new float[]{(float) rel.x, (float) rel.y, (float) rel.z, hole.rs, 1.0f, hole.supernovaProgress, 0.0f});
        }
        for (var ds : com.frieren.magic.client.ClientAccess.getActiveDooms()) {
            var pkt = ds.pkt;
            if (pkt.phase() >= com.frieren.magic.spell.DoomManager.PHASE_OPENING) {
                float rs = Mth.lerp(partialTick, ds.prevRs, ds.currRs);
                if (rs > 0.05f) {
                    Vec3 rel = new Vec3(pkt.x(), pkt.y(), pkt.z()).subtract(camPos);
                    holes.add(new float[]{(float) rel.x, (float) rel.y, (float) rel.z, rs, 1.0f, pkt.supernovaProgress(), 1.0f});
                }
            }
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (Player player : mc.level.players()) {
                if ("black_hole".equals(SUSTAINED_CASTS.get(player.getUUID())) && player.isUsingItem()) {
                    int elapsedTicks = TIMELINE.age(player.getUUID());
                    float rs = com.frieren.magic.spell.BlackHoleSpell.computeRsForTicks(elapsedTicks);
                    Vec3 eyePos = player.getEyePosition(partialTick);
                    Vec3 look = player.getViewVector(partialTick).normalize();
                    Vec3 center = eyePos.add(look.scale(4.5 + rs * 2.2));
                    Vec3 rel = center.subtract(camPos);
                    holes.add(new float[]{(float) rel.x, (float) rel.y, (float) rel.z, rs, 1.0f, 0.0f, 0.0f});
                }
            }
        }
        return holes;
    }

    /**
     * Collects all active Zoltraak (1), Judradjim (2), and Vollzanbel (3) beams for screen-space raytraced rendering.
     * Each array: {type, sx, sy, sz, ex, ey, ez, fade, radius, seed} (positions relative to camPos).
     */
    public static List<float[]> getActivePostBeams(Vec3 camPos, float partialTick) {
        List<float[]> list = new java.util.ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (Player player : mc.level.players()) {
                String spellId = SUSTAINED_CASTS.get(player.getUUID());
                if (spellId == null || !player.isUsingItem()) continue;
                if (!"zoltraak".equals(spellId) && !"vollzanbel".equals(spellId)) continue;

                Vec3 eyePos = player.getEyePosition(partialTick);
                Vec3 look = player.getViewVector(partialTick).normalize();
                double range = "zoltraak".equals(spellId) ? 64.0 : 20.0;
                Vec3 start = eyePos.add(look.scale("zoltraak".equals(spellId) ? 2.15 : 1.75));
                Vec3 reach = eyePos.add(look.scale(range));
                BlockHitResult hit = mc.level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                Vec3 end = advancing(start, hit.getLocation(), ageTicks(player, partialTick),
                        "zoltraak".equals(spellId) ? BeamTiming.SINGLE : BeamTiming.FIRE);

                Vec3 rs = start.subtract(camPos);
                Vec3 re = end.subtract(camPos);
                float type = "zoltraak".equals(spellId) ? 1.0f : 3.0f;
                list.add(new float[]{type, (float) rs.x, (float) rs.y, (float) rs.z,
                        (float) re.x, (float) re.y, (float) re.z, 1.0f, 1.0f, 0.0f});
            }
        }
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if ("judradjim".equals(vfx.spellId) || "vollzanbel".equals(vfx.spellId)) {
                float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
                float fade = 1.0f - progress;
                if (fade > 0.02f) {
                    Vec3 rs = vfx.start.subtract(camPos);
                    Vec3 re = vfx.start.lerp(vfx.end, Math.min(1, (vfx.ageTicks + partialTick) / BeamTiming.BURST_TICKS)).subtract(camPos);
                    float type = "judradjim".equals(vfx.spellId) ? 2.0f : 3.0f;
                    list.add(new float[]{type, (float) rs.x, (float) rs.y, (float) rs.z,
                            (float) re.x, (float) re.y, (float) re.z, fade, vfx.radius, (vfx.seed % 1000L) * 0.13f});
                }
            }
        }
        return list;
    }

    static float barrierPulse(Vec3 point, float partialTick) {
        float pulse = 0;
        for (var fx : ACTIVE_EFFECTS) {
            if (!fx.spellId.startsWith("barrier_hit_") || fx.start.distanceToSqr(point) > 10) continue;
            float age = fx.ageTicks + partialTick;
            if ("barrier_hit_zoltraak_large".equals(fx.spellId)) {
                pulse = Math.max(pulse, .82f * Math.max(0, 1 - age / 8));
                continue;
            }
            double offset = fx.start.distanceTo(point) - age * .34;
            pulse = Math.max(pulse, (float)Math.max(0, 1 - Math.abs(offset) * 1.65) * Math.max(0, 1 - age / 10));
        }
        return pulse;
    }

    public static void triggerCameraShake(float intensity, int ticks) {
        if (intensity > shakeIntensity) {
            shakeIntensity = intensity;
        }
        if (ticks > shakeTicks) {
            shakeTicks = ticks;
        }
    }

    public static void triggerFovKick(float degrees) {
        if (degrees > fovKick) {
            fovKick = degrees;
        }
    }

    public static void addEffect(String spellId, double sx, double sy, double sz,
                                 double ex, double ey, double ez, float radius, int durationTicks) {
        ACTIVE_EFFECTS.add(new ActiveVfx(
                spellId,
                new Vec3(sx, sy, sz),
                new Vec3(ex, ey, ez),
                Math.max(0.0f, radius),
                Math.max(1, durationTicks),
                System.nanoTime()
        ));
        if ("judradjim".equals(spellId) || "bargland".equals(spellId) || "black_hole".equals(spellId)) {
            triggerCameraShake(0.75f, 8);
        } else if ("zoltraak_large".equals(spellId)) {
            if (com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_SCREEN_SHAKE.get()) {
                triggerCameraShake(com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_SHAKE_INTENSITY.get().floatValue(), 12);
            }
            if (com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_FOV_KICK.get()) {
                triggerFovKick(com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_FOV_KICK_DEGREES.get().floatValue());
            }
        } else if ("waldgose".equals(spellId) || "reelseiden".equals(spellId)) {
            triggerCameraShake(0.35f, 5);
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel)) return;
        ACTIVE_EFFECTS.clear();
        SUSTAINED_CASTS.clear();
        TIMELINE.clear();
        LAST_BEAM.clear();
        CLIENT_BLACK_HOLES.clear();
        VollzanbelFireParticles.clearAll();
        BarrierLevelRenderer.clearEffects();
        com.frieren.magic.client.ClientAccess.clearSpellEffects();
        shakeTicks = 0;
        shakeIntensity = fovKick = 0;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.level == null) return;

        TIMELINE.advance();
        SUSTAINED_CASTS.forEach((id, spell) -> {
            if (TIMELINE.expired(id)) {
                TIMELINE.remove(id);
                SUSTAINED_CASTS.remove(id);
                LAST_BEAM.remove(id);
            }
        });
        if (mc.player != null && mc.player.isUsingItem() && SUSTAINED_CASTS.containsKey(mc.player.getUUID())) {
            triggerCameraShake(0.22f, 2);
        }
        if (mc.player != null && com.frieren.magic.client.ClientAccess.hasActiveDoom()) {
            for (var ds : com.frieren.magic.client.ClientAccess.getActiveDooms()) {
                var pkt = ds.pkt;
                if (pkt.phase() >= com.frieren.magic.spell.DoomManager.PHASE_OPENING
                        && mc.player.position().distanceToSqr(pkt.x(), pkt.y(), pkt.z()) <= 52.0 * 52.0) {
                    triggerCameraShake(pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_COLLAPSE ? 0.95f : 0.28f, 3);
                }
            }
        }
        if (shakeTicks > 0) {
            shakeTicks--;
            shakeIntensity *= 0.85f;
        } else {
            shakeIntensity = 0.0f;
        }
        if (fovKick > 0.05f) {
            fovKick *= 0.82f;
        } else {
            fovKick = 0.0f;
        }

        ACTIVE_EFFECTS.removeIf(effect -> ++effect.ageTicks >= effect.durationTicks);

        // Tick de partículas físicas de Vollzanbel y generación en cono para lanzadores activos
        VollzanbelFireParticles.tick(mc.level);
        var activeCasters = collectActiveCasters(mc.level);
        if (!activeCasters.isEmpty()) {
            double maxRange = com.frieren.magic.ModConfig.VOLLZANBEL_RANGE.get();
            double pulseFreq = com.frieren.magic.ModConfig.VOLLZANBEL_PULSE_FREQUENCY_HZ.get();
            for (CasterEntry entry : activeCasters) {
                if (!"vollzanbel".equals(entry.spellId())) continue;
                var caster = entry.entity();
                Vec3 eyePos = caster.getEyePosition(1.0f);
                Vec3 look = caster.getViewVector(1.0f).normalize();
                Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                Vec3 right = look.cross(worldUp).normalize();
                Vec3 up = right.cross(look).normalize();
                double handSign = (caster.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;

                Vec3 start = eyePos.add(look.scale(1.65)).add(right.scale(handSign * 0.34)).add(up.scale(-0.14));
                Vec3 reach = start.add(look.scale(maxRange));
                BlockHitResult hit = mc.level.clip(new ClipContext(start, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
                boolean hasBlockHit = hit.getType() != HitResult.Type.MISS;
                Vec3 end = clipBlockAndMob(mc.level, start, look, maxRange, caster);
                Vec3 front = advancing(start, end, ageTicks(caster, 0), BeamTiming.FIRE);
                boolean hasImpact = (hasBlockHit || end.distanceToSqr(reach) > 0.05) && front.distanceToSqr(end) < .001;
                end = front;
                Vec3 impactNormal = hasBlockHit && end.distanceToSqr(hit.getLocation()) < .01
                        ? Vec3.atLowerCornerOf(hit.getDirection().getNormal()) : look.scale(-1.0);
                float pulseWave = (float) (0.5 + 0.5 * Math.sin((caster.tickCount / 20.0) * Math.PI * 2.0 * pulseFreq));
                VollzanbelFireParticles.spawnForCone(caster.getUUID(), start, look, end, hasImpact, impactNormal, pulseWave);
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if (shakeIntensity <= 0.01f) return;
        float t = (System.nanoTime() % 1_000_000_000L) / 1_000_000.0f;
        event.setYaw(event.getYaw() + Mth.sin(t * 0.45f) * shakeIntensity);
        event.setPitch(event.getPitch() + Mth.cos(t * 0.58f) * shakeIntensity * 0.8f);
        event.setRoll(event.getRoll() + Mth.sin(t * 0.71f) * shakeIntensity * 0.6f);
    }

    @SubscribeEvent
    public static void onComputeFov(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov event) {
        if (fovKick > 0.05f) {
            event.setFOV(event.getFOV() + fovKick);
        }
    }

    @SubscribeEvent
    public static void onComputeFogColor(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) {
        float doomFactor = getLocalDoomEnvFactor();
        if (doomFactor <= 0.01f) return;
        // Tinte carmesí (#7a1a3a = 0.478, 0.102, 0.227) oscureciendo cielo y niebla en la zona
        event.setRed(Mth.lerp(doomFactor * 0.85f, event.getRed(), 0.42f));
        event.setGreen(Mth.lerp(doomFactor * 0.90f, event.getGreen(), 0.06f));
        event.setBlue(Mth.lerp(doomFactor * 0.85f, event.getBlue(), 0.14f));
    }

    @SubscribeEvent
    public static void onRenderFog(net.neoforged.neoforge.client.event.ViewportEvent.RenderFog event) {
        float doomFactor = getLocalDoomEnvFactor();
        if (doomFactor <= 0.01f) return;
        float far = event.getFarPlaneDistance();
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), Mth.lerp(doomFactor, event.getNearPlaneDistance(), 4.0f)));
        event.setFarPlaneDistance(Mth.lerp(doomFactor * 0.72f, far, Math.min(far, 42.0f)));
        event.setCanceled(true);
    }

    private static float getLocalDoomEnvFactor() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !com.frieren.magic.client.ClientAccess.hasActiveDoom()) return 0.0f;
        float best = 0.0f;
        for (var ds : com.frieren.magic.client.ClientAccess.getActiveDooms()) {
            var pkt = ds.pkt;
            if (pkt.phase() < com.frieren.magic.spell.DoomManager.PHASE_OPENING) continue;
            double d = mc.player.position().distanceTo(new Vec3(pkt.x(), pkt.y(), pkt.z()));
            if (d < 64.0) {
                float f = (float) (1.0 - d / 64.0);
                if (pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_OPENING) {
                    f *= Mth.clamp(pkt.phaseTick() / 24.0f, 0.0f, 1.0f);
                } else if (pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_COLLAPSE) {
                    f *= (1.0f - pkt.supernovaProgress());
                }
                if (f > best) best = f;
            }
        }
        return Mth.clamp(best, 0.0f, 1.0f);
    }

    @SubscribeEvent
    public static void onRenderGui(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post event) {
        if (!net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR.equals(event.getName())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        boolean largeActive = isAnyCasterActive("zoltraak_large");
        boolean vollActive = isAnyCasterActive("vollzanbel");
        boolean showLarge = largeActive || com.frieren.magic.ModConfig.ZOLTRAAK_DEBUG_AXES.get();
        boolean showVoll = (vollActive && (com.frieren.magic.ModConfig.VOLLZANBEL_DEBUG_CONE.get()
                || com.frieren.magic.ModConfig.VOLLZANBEL_DEBUG_AXES.get()));
        boolean showCataLayers = com.frieren.magic.ModConfig.CATASTRAVIA_DEBUG_LAYER_HUD.get()
                && com.frieren.magic.client.ClientAccess.hasActiveCatastravia();
        boolean showCataNeedles = com.frieren.magic.ModConfig.CATASTRAVIA_DEBUG_NEEDLES_HUD.get()
                && com.frieren.magic.client.ClientAccess.hasActiveCatastravia();
        boolean showDoomHud = com.frieren.magic.ModConfig.DOOM_DEBUG_HUD.get()
                && com.frieren.magic.client.ClientAccess.hasActiveDoom();
        if (!showLarge && !showVoll && !showCataLayers && !showCataNeedles && !showDoomHud) return;

        var gui = event.getGuiGraphics();
        int y = 8;
        if (showLarge) {
            gui.drawString(mc.font, "[Large] Aros activos: " + lastActiveLargeRings, 8, y, 0xFFFFFFFF);
            y += 11;
        }
        if (showVoll) {
            boolean cull = com.frieren.magic.client.FrierenShaders.isVollzanbelCullingEnabled();
            gui.drawString(mc.font, "[Vollzanbel] Culling: " + (cull ? "ON" : "OFF (NO_CULL)"), 8, y, 0xFFFF5566);
            y += 11;
        }
        if (showCataLayers) {
            gui.drawString(mc.font, "[Catastravia] Capas en foco: " + lastCatastraviaFocusLayers, 8, y, 0xFFFFE566);
            y += 11;
        }
        if (showCataNeedles) {
            var needles = com.frieren.magic.client.ClientAccess.getClientNeedles();
            int fociCount = Math.max(1, com.frieren.magic.ModConfig.CATASTRAVIA_FOCI_COUNT.get());
            int[] perFocus = new int[fociCount];
            for (var n : needles) {
                int fi = n.focusIndex & 0xFF;
                if (fi < fociCount) perFocus[fi]++;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < fociCount; i++) {
                if (i > 0) sb.append(',');
                sb.append(perFocus[i]);
            }
            gui.drawString(mc.font, "[Catastravia] Agujas activas: " + needles.size() + " | Por foco: [" + sb + "]", 8, y, 0xFF99F6FF);
            y += 11;
        }
        if (showDoomHud) {
            for (var ds : com.frieren.magic.client.ClientAccess.getActiveDooms()) {
                var p = ds.pkt;
                String phaseName = switch (p.phase()) {
                    case 1 -> "CARGA";
                    case 2 -> "FORMACION";
                    case 3 -> "APERTURA";
                    case 4 -> "SUCCION";
                    case 5 -> "COLAPSO";
                    default -> "?";
                };
                gui.drawString(mc.font, String.format("[Doom] Fase: %s (%d) | Rs: %.2f | Origen: (%.1f, %.1f, %.1f)",
                        phaseName, p.phase(), p.rs(), p.x(), p.y(), p.z()), 8, y, 0xFFFF3355);
                y += 11;
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (!hasAnyActiveEffects()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        boolean bursts = !ACTIVE_EFFECTS.isEmpty() || !SUSTAINED_CASTS.isEmpty()
                || com.frieren.magic.client.ClientAccess.hasActiveDoom()
                || com.frieren.magic.client.ClientAccess.hasActiveNephtear()
                || com.frieren.magic.client.ClientAccess.hasActiveWaldgose()
                || (com.frieren.magic.client.ClientAccess.hasActiveCatastravia()
                    && !com.frieren.magic.ModConfig.CATASTRAVIA_BLOOM_DISABLED.get());
        boolean captured = bursts && FrierenBloomPipeline.captureScene();

        VertexConsumer emissive = bufferSource.getBuffer(EMISSIVE_TYPE);
        renderAllPass(emissive, poseStack, camPos, partialTick, false);
        renderSustainedPass(emissive, mc, poseStack, camPos, partialTick, false);
        bufferSource.endBatch(EMISSIVE_TYPE);

        VertexConsumer additive = bufferSource.getBuffer(ADDITIVE_TYPE);
        renderAllPass(additive, poseStack, camPos, partialTick, true);
        renderSustainedPass(additive, mc, poseStack, camPos, partialTick, true);
        bufferSource.endBatch(ADDITIVE_TYPE);

        // Custom GLSL Shader passes for all world-space spells (Zoltraak, Vollzanbel, Judradjim, Black Hole, Reelseiden, Waldgose, Sorganeil)
        if (!SUSTAINED_CASTS.isEmpty() || !collectActiveCasters(mc.level).isEmpty()
                || hasActiveEffect("vollzanbel") || hasActiveEffect("zoltraak_large") || hasActiveEffect("zoltraak_large_retract")) {
            renderSustainedShaderPass(bufferSource, mc, poseStack, camPos, partialTick);
        }

        // Humo de fondo de Catastravia ANTES del paso aditivo para no pintar manchas encima del brillo
        if (com.frieren.magic.client.ClientAccess.hasActiveCatastravia()) {
            VertexConsumer smokeConsumer = bufferSource.getBuffer(CATASTRAVIA_SMOKE_TYPE);
            renderCatastraviaSmokePass(smokeConsumer, mc, poseStack, camPos, partialTick);
            bufferSource.endBatch(CATASTRAVIA_SMOKE_TYPE);
        }

        if (com.frieren.magic.client.ClientAccess.hasActiveNephtear() || !ACTIVE_EFFECTS.isEmpty()) {
            VertexConsumer flatIce = bufferSource.getBuffer(FLAT_DEBUG_TYPE);
            renderNephtearHaloAndSpearsPass(flatIce, mc, poseStack, camPos, partialTick, false);
            bufferSource.endBatch(FLAT_DEBUG_TYPE);
        }

        // Estrellas doradas de 4 puntas de Catastravia con shader SDF procedural (sin rectángulos ni negro)
        lastCatastraviaFocusLayers = 0;
        if (com.frieren.magic.client.ClientAccess.hasActiveCatastravia()) {
            com.frieren.magic.client.ClientAccess.updateClientNeedles(mc.level);
            var starType = com.frieren.magic.client.FrierenShaders.getCatastraviaStarRenderType();
            com.frieren.magic.client.FrierenShaders.applyCatastraviaStarUniforms();
            VertexConsumer sparkConsumer = bufferSource.getBuffer(starType);
            renderCatastraviaStarsPass(sparkConsumer, mc, poseStack, camPos, partialTick);
            bufferSource.endBatch(starType);
        }

        // Renderizar cintas continuas, aros y chispas DESPUÉS del haz opaco / humo para depth test limpio
        boolean flatNeedles = com.frieren.magic.ModConfig.CATASTRAVIA_DEBUG_FLAT_NEEDLES.get();
        if (flatNeedles && com.frieren.magic.client.ClientAccess.hasActiveCatastravia()) {
            VertexConsumer flatConsumer = bufferSource.getBuffer(FLAT_DEBUG_TYPE);
            renderCatastraviaPhaseBPass(flatConsumer, mc, poseStack, camPos, partialTick);
            bufferSource.endBatch(FLAT_DEBUG_TYPE);
        }

        VertexConsumer whiteAdd = bufferSource.getBuffer(WHITE_ADDITIVE_TYPE);
        renderZoltraakLargeExtrasPass(whiteAdd, mc, poseStack, camPos, partialTick);
        if (!flatNeedles) {
            renderCatastraviaPhaseBPass(whiteAdd, mc, poseStack, camPos, partialTick);
        }
        renderNephtearHaloAndSpearsPass(whiteAdd, mc, poseStack, camPos, partialTick, true);
        renderMedrozobaltCoresPass(whiteAdd, poseStack, camPos, partialTick);
        renderFlightEffectsPass(whiteAdd, mc, poseStack, camPos, partialTick);
        renderBarrierHitEffectsPass(whiteAdd, mc, poseStack, camPos, partialTick);
        renderAonEffectsPass(whiteAdd, mc, poseStack, camPos, partialTick);
        bufferSource.endBatch(WHITE_ADDITIVE_TYPE);

        // Medias lunas de Catastravia con textura RGBA real y mipmaps
        if (com.frieren.magic.client.ClientAccess.hasActiveCatastravia()) {
            VertexConsumer crescentConsumer = bufferSource.getBuffer(CATASTRAVIA_CRESCENT_TYPE);
            renderCatastraviaCrescentsPass(crescentConsumer, mc, poseStack, camPos, partialTick);
            bufferSource.endBatch(CATASTRAVIA_CRESCENT_TYPE);

            var hexType = com.frieren.magic.client.FrierenShaders.getCatastraviaHexRenderType();
            com.frieren.magic.client.FrierenShaders.applyCatastraviaHexUniforms();
            VertexConsumer hexConsumer = bufferSource.getBuffer(hexType);
            renderCatastraviaHexBarrierPass(hexConsumer, mc, poseStack, camPos, partialTick);
            bufferSource.endBatch(hexType);
        }

        lastActiveLargeRings = 0;
        VertexConsumer runicRings = bufferSource.getBuffer(RUNIC_RING_TYPE);
        renderZoltraakLargeRunicRingsPass(runicRings, mc, poseStack, camPos, partialTick);
        bufferSource.endBatch(RUNIC_RING_TYPE);
        VollzanbelFireParticles.render(bufferSource, poseStack, camPos, partialTick);
        if (!CLIENT_BLACK_HOLES.isEmpty() || !SUSTAINED_CASTS.isEmpty() || com.frieren.magic.client.ClientAccess.hasActiveDoom()) {
            renderAllBlackHoles(bufferSource, mc, poseStack, camPos, partialTick);
        }
        if (com.frieren.magic.client.ClientAccess.hasActiveDoom()) {
            renderDoomStagesPass(bufferSource, mc, poseStack, camPos, partialTick);
        }
        if (!ACTIVE_EFFECTS.isEmpty() || com.frieren.magic.client.ClientAccess.hasActiveWaldgose()) {
            renderActiveEffectsShaderPass(bufferSource, poseStack, camPos, partialTick);
        }
        var material = com.frieren.magic.client.FrierenShaders.spellMaterial();
        if (material != null && (!ACTIVE_EFFECTS.isEmpty() || com.frieren.magic.client.ClientFlightHandler.hasFlyingPlayers())) {
            var batch = new SpellMaterials(bufferSource.getBuffer(material), poseStack.last().pose(), camPos);
            for (var fx : ACTIVE_EFFECTS) {
                if ("barrier_hit_zoltraak_large".equals(fx.spellId)) continue;
                String kind = fx.spellId.startsWith("barrier_hit_") ? "barrier_hit" : fx.spellId;
                batch.effect(kind, fx.start, fx.end, fx.radius, (fx.ageTicks + partialTick) / fx.durationTicks);
            }
            for (Player player : mc.level.players()) {
                if (com.frieren.magic.client.ClientFlightHandler.isFlying(player.getUUID())) {
                    Vec3 velocity = player.position().subtract(player.xOld, player.yOld, player.zOld);
                    if (velocity.lengthSqr() < 9) batch.flight(player.getPosition(partialTick), velocity,
                            (player.tickCount + partialTick) / 20.0);
                }
            }
            bufferSource.endBatch(material);
        }
        if (captured) FrierenBloomPipeline.compositeSpells();
    }

    private static void renderDoomStagesPass(MultiBufferSource.BufferSource bufferSource, Minecraft mc,
                                             PoseStack poseStack, Vec3 camPos, float partialTick) {
        float timeSec = ((mc.level != null ? mc.level.getGameTime() : 0L) + partialTick) / 20.0f;
        boolean flatDebug = com.frieren.magic.ModConfig.DOOM_DEBUG_FLAT.get();
        String quality = com.frieren.magic.ModConfig.DOOM_QUALITY.get();
        int trailMul = "LOW".equalsIgnoreCase(quality) ? 1 : ("MEDIUM".equalsIgnoreCase(quality) ? 2 : 3);

        // 1. FASE 1 (CARGA): Estrella roja muy pequeña en la mano (del tamaño de la mano)
        var starType = com.frieren.magic.client.FrierenShaders.getDoomStarRenderType();
        com.frieren.magic.client.FrierenShaders.applyDoomStarUniforms(timeSec);
        VertexConsumer starConsumer = bufferSource.getBuffer(starType);
        for (var ds : com.frieren.magic.client.ClientAccess.getActiveDooms()) {
            var pkt = ds.pkt;
            if (pkt.phase() != com.frieren.magic.spell.DoomManager.PHASE_CHARGE) continue;
            Vec3 center = ds.prevPos.lerp(ds.currPos, partialTick);
            var ownerEnt = mc.level != null ? mc.level.getEntity(pkt.ownerId()) : null;
            if (ownerEnt instanceof net.minecraft.world.entity.LivingEntity le) {
                Vec3 eye = le.getEyePosition(partialTick);
                Vec3 look = le.getViewVector(partialTick).normalize();
                Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                Vec3 right = look.cross(worldUp).normalize();
                Vec3 up = right.cross(look).normalize();
                double handSign = (le.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
                center = eye.add(look.scale(0.85)).add(right.scale(handSign * 0.34)).add(up.scale(-0.18));
            }
            float prog = Mth.clamp((pkt.phaseTick() + partialTick) / 22.0f, 0.0f, 1.0f);
            float size = 0.22f + prog * 0.16f + 0.04f * Mth.sin(timeSec * 22.0f);

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            drawProceduralStarQuad(starConsumer, poseStack.last().pose(), center, camPos, size, 255, 10, 30, 235);
            poseStack.popPose();
        }
        bufferSource.endBatch(starType);

        // 2. FASE 2 (FORMACIÓN): Sube al cielo y forma esfera negra pequeña e inestable
        VertexConsumer darkConsumer = bufferSource.getBuffer(FLAT_DEBUG_TYPE);
        for (var ds : com.frieren.magic.client.ClientAccess.getActiveDooms()) {
            var pkt = ds.pkt;
            if (pkt.phase() != com.frieren.magic.spell.DoomManager.PHASE_FORMATION) continue;
            Vec3 center = ds.prevPos.lerp(ds.currPos, partialTick);
            float wobble = 0.88f + 0.16f * Mth.sin(timeSec * 28.0f);
            float rad = (0.30f + 0.55f * Mth.clamp((pkt.phaseTick() + partialTick) / 28.0f, 0.0f, 1.0f)) * wobble;

            poseStack.pushPose();
            poseStack.translate(center.x - camPos.x, center.y - camPos.y, center.z - camPos.z);
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(timeSec * 120.0f));
            poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(timeSec * 85.0f));
            if (flatDebug) {
                drawShadedCube3D(darkConsumer, poseStack.last().pose(), rad, 180, 20, 40, 220);
            } else {
                drawShadedCube3D(darkConsumer, poseStack.last().pose(), rad, 4, 2, 4, 255);
            }
            poseStack.popPose();
        }
        bufferSource.endBatch(FLAT_DEBUG_TYPE);

        // 3. Estelas rojas orbitales (FASE 2) + Estelas curvas de materia hacia el agujero (FASES 3-4)
        var trailType = flatDebug ? FLAT_DEBUG_TYPE : WHITE_ADDITIVE_TYPE;
        VertexConsumer trailConsumer = bufferSource.getBuffer(trailType);
        for (var ds : com.frieren.magic.client.ClientAccess.getActiveDooms()) {
            var pkt = ds.pkt;
            Vec3 center = ds.prevPos.lerp(ds.currPos, partialTick);

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            if (pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_FORMATION) {
                int rings = 3;
                int segs = 10;
                Vec3[] pts = new Vec3[segs + 1];
                float[] w = new float[segs + 1];
                int[] rr = new int[segs + 1], gg = new int[segs + 1], bb = new int[segs + 1], aa = new int[segs + 1];

                for (int ring = 0; ring < rings; ring++) {
                    double tiltX = (ring - 1) * 0.55;
                    double tiltZ = ring * 0.42;
                    double orbitR = 1.65 + ring * 0.65;
                    int streaks = 2 + trailMul;
                    for (int st = 0; st < streaks; st++) {
                        double baseAng = timeSec * (6.8 + ring * 1.9) + st * (Math.PI * 2.0 / streaks) + ring;
                        for (int s = 0; s <= segs; s++) {
                            float u = (float) s / segs;
                            double a = baseAng - (1.0 - u) * 1.15;
                            double lx = Math.cos(a) * orbitR;
                            double lz = Math.sin(a) * orbitR;
                            double ly = Math.sin(a + tiltZ) * orbitR * Math.sin(tiltX);
                            pts[s] = center.add(lx, ly, lz);
                            w[s] = 0.08f + 0.14f * u;
                            rr[s] = 255;
                            gg[s] = flatDebug ? 40 : (int) Mth.lerp(u, 10, 220);
                            bb[s] = flatDebug ? 60 : (int) Mth.lerp(u, 30, 190);
                            aa[s] = (int) (225 * u);
                        }
                        drawContinuousRibbon(trailConsumer, mat, pts, w, rr, gg, bb, aa, camPos, true, 0.6f, 0.8f);
                    }
                }
            } else if (pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_OPENING
                    || pkt.phase() == com.frieren.magic.spell.DoomManager.PHASE_SUCTION) {
                float rs = Mth.lerp(partialTick, ds.prevRs, ds.currRs);
                int streamCount = 6 * trailMul;
                int segs = 12;
                Vec3[] pts = new Vec3[segs + 1];
                float[] w = new float[segs + 1];
                int[] rr = new int[segs + 1], gg = new int[segs + 1], bb = new int[segs + 1], aa = new int[segs + 1];
                Random rand = new Random(pkt.id() * 8191L);

                for (int i = 0; i < streamCount; i++) {
                    double baseAng = rand.nextDouble() * Math.PI * 2.0;
                    double elev = (rand.nextDouble() - 0.5) * 1.4;
                    float cycle = ((timeSec * 0.55f) + (i / (float) streamCount)) % 1.0f;
                    double outerR = rs * (3.2 + (i % 4) * 0.9);
                    double innerR = rs * 1.05;
                    boolean palePink = (i % 2 == 0);

                    for (int s = 0; s <= segs; s++) {
                        float u = (float) s / segs;
                        float t = Mth.clamp(cycle - (1.0f - u) * 0.22f, 0.0f, 1.0f);
                        double r = Mth.lerp(t, outerR, innerR);
                        double ang = baseAng + t * 2.6;
                        double y = Math.sin(ang * 0.7 + elev) * r * 0.35;
                        pts[s] = center.add(Math.cos(ang) * r, y, Math.sin(ang) * r);
                        w[s] = (0.06f + 0.14f * u) * (1.0f - t * 0.35f);
                        if (flatDebug) {
                            rr[s] = 255; gg[s] = 100; bb[s] = 160; aa[s] = 200;
                        } else if (palePink) {
                            rr[s] = (int) Mth.lerp(t, 217, 255);
                            gg[s] = (int) Mth.lerp(t, 160, 243);
                            bb[s] = (int) Mth.lerp(t, 176, 214);
                            aa[s] = (int) (185 * Mth.sin(u * (float) Math.PI) * (1.0f - t * 0.25f));
                        } else {
                            rr[s] = 255;
                            gg[s] = (int) Mth.lerp(t, 10, 215);
                            bb[s] = (int) Mth.lerp(t, 30, 175);
                            aa[s] = (int) (195 * Mth.sin(u * (float) Math.PI) * (1.0f - t * 0.25f));
                        }
                    }
                    drawContinuousRibbon(trailConsumer, mat, pts, w, rr, gg, bb, aa, camPos, true, 0.8f, 1.0f);
                }
            }
            poseStack.popPose();
        }
        bufferSource.endBatch(trailType);
    }

    private static void renderActiveEffectsShaderPass(MultiBufferSource.BufferSource bufferSource,
                                                      PoseStack poseStack, Vec3 camPos, float partialTick) {
        var lightningType = com.frieren.magic.client.FrierenShaders.getJudradjimLightningRenderType();
        VertexConsumer lightningConsumer = bufferSource.getBuffer(lightningType);
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!"judradjim".equals(vfx.spellId)) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            float fade = 1.0f - progress;
            int alpha = (int) (255 * fade);
            if (alpha <= 4) continue;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            Random rand = new Random(vfx.seed + (vfx.ageTicks / 2) * 31L);
            drawJudradjimElectricNetwork(lightningConsumer, mat, camPos, vfx.start,
                    vfx.start.lerp(vfx.end, Math.min(1, (vfx.ageTicks + partialTick) / BeamTiming.BURST_TICKS)), rand, alpha);
            poseStack.popPose();
        }
        bufferSource.endBatch(lightningType);

        var sorganeilType = com.frieren.magic.client.FrierenShaders.getSorganeilBindingRenderType();
        VertexConsumer sorganeilConsumer = bufferSource.getBuffer(sorganeilType);
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!"sorganeil".equals(vfx.spellId)) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            int alpha = (int) (255 * Math.min(1.0f, (1.0f - progress) * 1.5f));
            if (alpha <= 4) continue;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            drawSorganeilFigure8Bands(sorganeilConsumer, mat, vfx.end, vfx.radius, progress, alpha, true);
            poseStack.popPose();
        }
        bufferSource.endBatch(sorganeilType);

        var slashType = com.frieren.magic.client.FrierenShaders.getReelseidenSlashRenderType();
        VertexConsumer slashConsumer = bufferSource.getBuffer(slashType);
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!"reelseiden".equals(vfx.spellId)) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            int alpha = (int) (250 * (1.0f - progress));
            if (alpha <= 4) continue;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            Vec3 look = vfx.end.subtract(vfx.start);
            if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
            look = look.normalize();
            Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = look.cross(worldUp).normalize();
            Vec3 up = right.cross(look).normalize();
            Vec3 center = vfx.start.add(look.scale(vfx.radius * 0.55));
            float slashR = vfx.radius * (0.55f + progress * 0.55f);

            for (int arc = 0; arc < 3; arc++) {
                float angle = arc * (float) (Math.PI / 3.0) + 0.35f;
                Vec3 planeV = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))).normalize();
                drawShaderCrescent(slashConsumer, mat, center, look, planeV, slashR, 0.24f, 140, 255, 245, alpha);
            }
            poseStack.popPose();
        }
        bufferSource.endBatch(slashType);

        var windType = com.frieren.magic.client.FrierenShaders.getWindVortexRenderType();
        VertexConsumer windConsumer = bufferSource.getBuffer(windType);
        float windTime = ((Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L) + partialTick) / 20.0f;

        // 1. Tornados de Waldgose anclados al suelo (+ versión incendiada por Daosdorg)
        for (var pkt : com.frieren.magic.client.ClientAccess.getActiveWaldgose()) {
            Vec3 base = new Vec3(pkt.x(), pkt.y(), pkt.z());
            float fade = 1.0f - Math.max(0.0f, (pkt.lifeProgress() - 0.80f) / 0.20f);
            int alpha = Mth.clamp((int) (225 * fade), 10, 235);
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            drawGroundTornadoVortex(windConsumer, poseStack.last().pose(), base, pkt.radius(), pkt.height(), pkt.ignited(), windTime, alpha);
            poseStack.popPose();
        }

        // 2. Daosdorg independiente + Medrozobalt (torbellino oscuro dentado con núcleos cian)
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if ("daosdorg".equals(vfx.spellId)) {
                float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
                int alpha = Mth.clamp((int) (225 * (1.0f - progress * progress)), 8, 235);
                poseStack.pushPose();
                poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                drawGroundTornadoVortex(windConsumer, poseStack.last().pose(), vfx.start, vfx.radius * 0.92f, 12.0f, true, windTime + vfx.seed * 0.001f, alpha);
                poseStack.popPose();
            } else if ("medrozobalt".equals(vfx.spellId)) {
                float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
                int alpha = Mth.clamp((int) (235 * Math.sin(Math.min(1.0f, progress * 1.15f) * Math.PI)), 8, 240);
                poseStack.pushPose();
                poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                drawMedrozobaltJaggedVortex(windConsumer, poseStack.last().pose(), vfx, progress, windTime, alpha);
                poseStack.popPose();
            }
        }
        bufferSource.endBatch(windType);
    }

    private static void drawBillboardLightning(VertexConsumer consumer, Matrix4f mat, Vec3 camPos,
                                               Vec3 start, Vec3 end, int segments, float jitter,
                                               float widthStart, float widthEnd, Random rand,
                                               int r, int g, int b, int alpha) {
        int count = Math.max(2, segments) + 1;
        Vec3[] pts = new Vec3[count];
        float[] widths = new float[count];
        int[] rs = new int[count];
        int[] gs = new int[count];
        int[] bs = new int[count];
        int[] as = new int[count];
        Vec3 step = end.subtract(start).scale(1.0 / (count - 1));
        for (int i = 0; i < count; i++) {
            float t = (float) i / (count - 1);
            float env = Mth.sin(t * (float) Math.PI);
            pts[i] = (i == 0) ? start : (i == count - 1) ? end : start.add(step.scale(i)).add(
                    (rand.nextDouble() - 0.5) * jitter * env,
                    (rand.nextDouble() - 0.5) * jitter * env,
                    (rand.nextDouble() - 0.5) * jitter * env
            );
            widths[i] = Mth.lerp(t, widthStart, widthEnd);
            rs[i] = r;
            gs[i] = g;
            bs[i] = b;
            as[i] = alpha;
        }
        drawContinuousRibbon(consumer, mat, pts, widths, rs, gs, bs, as, camPos, false, 0.4f, 0.6f);
    }

    /**
     * Dibuja UNA sola cinta continua con vértices compartidos entre segmentos consecutivos (sin grietas ni escalones)
     * y desvanecimiento suave de alfa al acercarse a la cámara.
     */
    public static void drawContinuousRibbon(VertexConsumer consumer, Matrix4f mat,
                                             Vec3[] pts, float[] halfWidths,
                                             int[] r, int[] g, int[] bl, int[] alpha,
                                             Vec3 camPos, boolean fullEntityFormat,
                                             float nearFadeStart, float nearFadeRange) {
        int n = pts.length;
        if (n < 2) return;

        Vec3[] left = new Vec3[n];
        Vec3[] right = new Vec3[n];
        int[] effAlpha = new int[n];
        Vec3 prevSide = null;

        for (int i = 0; i < n; i++) {
            Vec3 tan = (i == 0) ? pts[1].subtract(pts[0])
                    : (i == n - 1) ? pts[n - 1].subtract(pts[n - 2])
                    : pts[i + 1].subtract(pts[i - 1]);
            if (tan.lengthSqr() < 1e-8) {
                tan = (i > 0) ? pts[i].subtract(pts[0]) : new Vec3(0, 0, 1);
            }
            Vec3 toCam = camPos.subtract(pts[i]);
            double camDist = toCam.length();
            if (camDist < 1e-4) toCam = new Vec3(0, 1, 0);

            Vec3 side = tan.cross(toCam);
            if (side.lengthSqr() < 1e-7) {
                Vec3 fallbackUp = Math.abs(tan.normalize().y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                side = tan.cross(fallbackUp);
            }
            if (side.lengthSqr() < 1e-7) side = new Vec3(1, 0, 0);
            side = side.normalize();
            if (prevSide != null && side.dot(prevSide) < 0.0) {
                side = side.scale(-1.0);
            }
            prevSide = side;

            float camFade = nearFadeRange > 0.0f
                    ? Mth.clamp((float) ((camDist - nearFadeStart) / nearFadeRange), 0.0f, 1.0f)
                    : 1.0f;
            effAlpha[i] = Mth.clamp(Math.round(alpha[i] * camFade), 0, 255);
            left[i] = pts[i].subtract(side.scale(halfWidths[i]));
            right[i] = pts[i].add(side.scale(halfWidths[i]));
        }

        int light = LightTexture.FULL_BRIGHT;
        for (int i = 0; i < n - 1; i++) {
            if (effAlpha[i] <= 2 && effAlpha[i + 1] <= 2) continue;
            float u0 = (float) i / (n - 1);
            float u1 = (float) (i + 1) / (n - 1);
            if (fullEntityFormat) {
                consumer.addVertex(mat, (float) left[i].x, (float) left[i].y, (float) left[i].z)
                        .setColor(r[i], g[i], bl[i], effAlpha[i]).setUv(u0, 0.0f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
                consumer.addVertex(mat, (float) right[i].x, (float) right[i].y, (float) right[i].z)
                        .setColor(r[i], g[i], bl[i], effAlpha[i]).setUv(u0, 1.0f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
                consumer.addVertex(mat, (float) right[i + 1].x, (float) right[i + 1].y, (float) right[i + 1].z)
                        .setColor(r[i + 1], g[i + 1], bl[i + 1], effAlpha[i + 1]).setUv(u1, 1.0f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
                consumer.addVertex(mat, (float) left[i + 1].x, (float) left[i + 1].y, (float) left[i + 1].z)
                        .setColor(r[i + 1], g[i + 1], bl[i + 1], effAlpha[i + 1]).setUv(u1, 0.0f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            } else {
                consumer.addVertex(mat, (float) left[i].x, (float) left[i].y, (float) left[i].z)
                        .setColor(r[i], g[i], bl[i], effAlpha[i]).setUv(u0, 0.0f);
                consumer.addVertex(mat, (float) right[i].x, (float) right[i].y, (float) right[i].z)
                        .setColor(r[i], g[i], bl[i], effAlpha[i]).setUv(u0, 1.0f);
                consumer.addVertex(mat, (float) right[i + 1].x, (float) right[i + 1].y, (float) right[i + 1].z)
                        .setColor(r[i + 1], g[i + 1], bl[i + 1], effAlpha[i + 1]).setUv(u1, 1.0f);
                consumer.addVertex(mat, (float) left[i + 1].x, (float) left[i + 1].y, (float) left[i + 1].z)
                        .setColor(r[i + 1], g[i + 1], bl[i + 1], effAlpha[i + 1]).setUv(u1, 0.0f);
            }
        }
    }

    private static void drawBillboardBeamSegment(VertexConsumer consumer, Matrix4f mat,
                                                 Vec3 a, Vec3 b, Vec3 camPos,
                                                 float halfWidthA, float halfWidthB,
                                                 float u0, float u1,
                                                 int r, int g, int bl, int alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-6) return;
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 toCam = camPos.subtract(mid);
        if (toCam.lengthSqr() < 1e-6) toCam = new Vec3(0, 1, 0);

        Vec3 side = dir.cross(toCam);
        if (side.lengthSqr() < 1e-6) {
            Vec3 fallbackUp = Math.abs(dir.normalize().y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            side = dir.cross(fallbackUp);
        }
        side = side.normalize();

        Vec3 s0 = a.subtract(side.scale(halfWidthA));
        Vec3 s1 = a.add(side.scale(halfWidthA));
        Vec3 e1 = b.add(side.scale(halfWidthB));
        Vec3 e0 = b.subtract(side.scale(halfWidthB));

        consumer.addVertex(mat, (float) s0.x, (float) s0.y, (float) s0.z).setColor(r, g, bl, alpha).setUv(u0, 0.0f);
        consumer.addVertex(mat, (float) s1.x, (float) s1.y, (float) s1.z).setColor(r, g, bl, alpha).setUv(u0, 1.0f);
        consumer.addVertex(mat, (float) e1.x, (float) e1.y, (float) e1.z).setColor(r, g, bl, alpha).setUv(u1, 1.0f);
        consumer.addVertex(mat, (float) e0.x, (float) e0.y, (float) e0.z).setColor(r, g, bl, alpha).setUv(u1, 0.0f);
    }

    private static void drawShaderCrescent(VertexConsumer consumer, Matrix4f mat, Vec3 center,
                                           Vec3 planeU, Vec3 planeV, float radius, float halfWidth,
                                           int r, int g, int b, int alpha) {
        int steps = 16;
        for (int i = 0; i < steps; i++) {
            float t0 = (float) i / steps;
            float t1 = (float) (i + 1) / steps;
            float ang0 = -1.25f + t0 * 2.5f;
            float ang1 = -1.25f + t1 * 2.5f;

            Vec3 dir0 = planeU.scale(Math.cos(ang0)).add(planeV.scale(Math.sin(ang0)));
            Vec3 dir1 = planeU.scale(Math.cos(ang1)).add(planeV.scale(Math.sin(ang1)));
            Vec3 p0In = center.add(dir0.scale(radius - halfWidth));
            Vec3 p0Out = center.add(dir0.scale(radius + halfWidth));
            Vec3 p1Out = center.add(dir1.scale(radius + halfWidth));
            Vec3 p1In = center.add(dir1.scale(radius - halfWidth));

            consumer.addVertex(mat, (float) p0In.x, (float) p0In.y, (float) p0In.z).setColor(r, g, b, alpha).setUv(t0, 0.0f);
            consumer.addVertex(mat, (float) p0Out.x, (float) p0Out.y, (float) p0Out.z).setColor(r, g, b, alpha).setUv(t0, 1.0f);
            consumer.addVertex(mat, (float) p1Out.x, (float) p1Out.y, (float) p1Out.z).setColor(r, g, b, alpha).setUv(t1, 1.0f);
            consumer.addVertex(mat, (float) p1In.x, (float) p1In.y, (float) p1In.z).setColor(r, g, b, alpha).setUv(t1, 0.0f);
        }
    }

    private static void renderSustainedShaderPass(MultiBufferSource.BufferSource bufferSource, Minecraft mc, PoseStack poseStack,
                                                  Vec3 camPos, float partialTick) {
        if (mc.level == null) return;

        var activeCasters = collectActiveCasters(mc.level);

        // 1. ZOLTRAAK SINGLE (grosor constante con núcleo blanco sobreexpuesto y borde azul eléctrico, sin bola en el origen)
        com.frieren.magic.client.FrierenShaders.applyZoltraakBeamUniforms(false);
        var zoltraakType = com.frieren.magic.client.FrierenShaders.getZoltraakBeamRenderType();
        VertexConsumer zoltraakConsumer = bufferSource.getBuffer(zoltraakType);
        for (CasterEntry entry : activeCasters) {
            String spellId = entry.spellId();
            if (!spellId.startsWith("zoltraak")) continue;
            if ("zoltraak_rapid".equals(spellId) || "zoltraak_large".equals(spellId)) continue;
            var caster = entry.entity();

            Vec3 look = caster.getViewVector(partialTick).normalize();
            Vec3 start = getSingleCircleCenter(caster, partialTick);
            double range = com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_RANGE.get();
            Vec3 end = advancing(start, beamPath(caster, look, range, partialTick, false).end(),
                    ageTicks(caster, partialTick), BeamTiming.SINGLE);
            if (end.subtract(start).dot(look) <= 0) continue;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            float hw = 0.41f;
            int segs = 24;
            for (int i = 0; i < segs; i++) {
                float t0 = (float) i / segs;
                float t1 = (float) (i + 1) / segs;
                drawBillboardBeamSegment(zoltraakConsumer, mat, start.lerp(end, t0), start.lerp(end, t1),
                        camPos, hw, hw, t0, t1, 255, 255, 255, 255);
            }
            if (com.frieren.magic.ModConfig.ZOLTRAAK_DEBUG_AXES.get()) {
                drawDebugOriginAxes(zoltraakConsumer, mat, start, camPos);
            }
            poseStack.popPose();
        }
        bufferSource.endBatch(zoltraakType);

        // 1B. ZOLTRAAK LARGE (cintura + ondas vivas + contorno irregular + motas sutiles + ciclo de vida)
        var zoltraakLargeType = com.frieren.magic.client.FrierenShaders.getZoltraakLargeRenderType();
        float chargeSec = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_CHARGE_SEC.get().floatValue();
        float expandSpeed = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_EXPAND_SPEED.get().floatValue();
        for (CasterEntry entry : activeCasters) {
            if (!"zoltraak_large".equals(entry.spellId())) continue;
            var caster = entry.entity();

            Vec3 eyePos = caster.getEyePosition(partialTick);
            Vec3 look = caster.getViewVector(partialTick).normalize();
            Vec3 start = eyePos.add(look.scale(2.5));
            double range = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RANGE.get();
            var path = beamPath(caster, look, range, partialTick, true);
            Vec3 end = path.end();
            double fullLen = start.distanceTo(end);

            float elapsedSec = (caster instanceof Player)
                    ? (TIMELINE.age(caster.getUUID()) + partialTick) / 20.0f
                    : (caster.tickCount + partialTick) / 20.0f;

            // The dark filaments flow into the luminous seal, behind the expanding bell.
            float charge = caster instanceof Player ? Mth.clamp(elapsedSec / Math.max(.01f,chargeSec),0,1) : 1;
            if (charge > .12f && end.subtract(start).dot(look) > 0) {
                poseStack.pushPose();
                poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                drawInkIntake(bufferSource.getBuffer(FLAT_DEBUG_TYPE), poseStack.last().pose(),
                        start, look, elapsedSec, charge, camPos);
                bufferSource.endBatch(FLAT_DEBUG_TYPE);
                poseStack.popPose();
            }
            if (caster instanceof Player && elapsedSec < chargeSec) {
                continue;
            }
            float beamSec = (caster instanceof Player) ? (elapsedSec - chargeSec) : elapsedSec;
            double curLen = com.frieren.magic.spell.BeamTiming.length(fullLen, elapsedSec,
                    caster instanceof Player ? chargeSec : 0, expandSpeed);
            if (end.subtract(start).dot(look) <= 0) {
                LAST_BEAM.remove(caster.getUUID());
                if (path.shield() != null) {
                    poseStack.pushPose();
                    poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                    drawShieldSpill(bufferSource.getBuffer(FLAT_DEBUG_TYPE), poseStack.last().pose(),
                            path.shield().point(), path.shield().normal(), beamSec, camPos);
                    bufferSource.endBatch(FLAT_DEBUG_TYPE);
                    poseStack.popPose();
                }
                continue;
            }
            float expandProgress = (float) Mth.clamp(curLen / Math.max(fullLen, 1.0), 0.0, 1.0);
            float initialPulse = 1.0f + 0.24f * (float) Math.exp(-beamSec * 9.0f);
            Vec3 curEnd = start.add(look.scale(curLen));

            if (caster instanceof Player) LAST_BEAM.put(caster.getUUID(), new BeamFrame(start, curEnd));
            com.frieren.magic.client.FrierenShaders.applyZoltraakLargeUniforms(expandProgress, look, path.shield(), camPos);
            VertexConsumer zoltraakLargeConsumer = bufferSource.getBuffer(zoltraakLargeType);
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            drawZoltraakLargeTrumpet(zoltraakLargeConsumer, mat, start, curEnd, look,
                    initialPulse, 1.0f, beamSec, expandProgress < 0.98f, path.shield() != null && curLen >= fullLen - .05);
            if (com.frieren.magic.ModConfig.ZOLTRAAK_DEBUG_AXES.get()) {
                drawDebugOriginAxes(zoltraakLargeConsumer, mat, start, camPos);
            }
            bufferSource.endBatch(zoltraakLargeType);
            if (path.shield() != null && curLen >= fullLen - .05) {
                drawShieldSpill(bufferSource.getBuffer(FLAT_DEBUG_TYPE), mat, path.shield().point(),
                        path.shield().normal(), beamSec, camPos);
                bufferSource.endBatch(FLAT_DEBUG_TYPE);
            }
            poseStack.popPose();
        }
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!"zoltraak_large".equals(vfx.spellId) && !"zoltraak_large_retract".equals(vfx.spellId)) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            Vec3 look = vfx.end.subtract(vfx.start);
            if (look.lengthSqr() < 1e-6) continue;
            double fullLen = look.length();
            look = look.normalize();

            float timeSec = (vfx.ageTicks + partialTick) / 20.0f;
            float expandProg = 1.0f;
            float alphaMult = 1.0f;
            var burstShield = vfx.largeContact(look, partialTick);
            Vec3 limit = burstShield == null ? vfx.end : burstShield.axisPoint();
            Vec3 curEnd;
            if ("zoltraak_large_retract".equals(vfx.spellId)) {
                float retractFrac = 1.0f - progress;
                curEnd = vfx.start.add(look.scale(fullLen * Math.max(0.08f, retractFrac)));
                alphaMult = retractFrac;
            } else {
                float expandT = Mth.clamp(progress * vfx.durationTicks / BeamTiming.BURST_TICKS, 0.0f, 1.0f);
                expandProg = 1.0f - (1.0f - expandT) * (1.0f - expandT);
                alphaMult = progress > 0.78f ? 1.0f - ((progress - 0.78f) / 0.22f) : 1.0f;
                curEnd = vfx.start.lerp(limit, expandProg);
            }
            com.frieren.magic.client.FrierenShaders.applyZoltraakLargeUniforms(expandProg, look, burstShield, camPos);
            VertexConsumer zoltraakLargeConsumer = bufferSource.getBuffer(zoltraakLargeType);
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            boolean contact = burstShield != null && expandProg >= 1 && !"zoltraak_large_retract".equals(vfx.spellId);
            drawZoltraakLargeTrumpet(zoltraakLargeConsumer, mat, vfx.start, curEnd, look,
                    1.0f, alphaMult, timeSec, expandProg < 0.98f, contact);
            bufferSource.endBatch(zoltraakLargeType);
            if (contact) {
                drawShieldSpill(bufferSource.getBuffer(FLAT_DEBUG_TYPE), mat, burstShield.point(),
                        burstShield.normal(), timeSec, camPos, alphaMult);
                bufferSource.endBatch(FLAT_DEBUG_TYPE);
            }
            poseStack.popPose();
        }

        // 2. VOLLZANBEL — Cono 3D cel-shaded en 2 pasadas (A oscura sin glow + B roja aditiva con pulso)
        renderVollzanbelPass(bufferSource, mc, poseStack, camPos, partialTick, false);
        renderVollzanbelPass(bufferSource, mc, poseStack, camPos, partialTick, true);

        // 3. JUDRADJIM (continuous electric network: branched arcs from staff snapping sharply toward target)
        var lightningType = com.frieren.magic.client.FrierenShaders.getJudradjimLightningRenderType();
        VertexConsumer lightningConsumer = bufferSource.getBuffer(lightningType);
        for (Player player : mc.level.players()) {
            String spellId = SUSTAINED_CASTS.get(player.getUUID());
            if (!"judradjim".equals(spellId) || !player.isUsingItem()) continue;

            Vec3 eyePos = player.getEyePosition(partialTick);
            Vec3 look = player.getViewVector(partialTick).normalize();
            Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = look.cross(worldUp).normalize();
            Vec3 staffTip = eyePos.add(look.scale(1.2)).add(right.scale(0.32)).add(0, -0.1, 0);
            Vec3 reach = eyePos.add(look.scale(64.0));
            BlockHitResult hit = mc.level.clip(new ClipContext(eyePos, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 end = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            Random rand = new Random((player.tickCount / 2) * 104729L + player.getId());
            if (BarrierPlane.first(mc.level, player, eyePos, staffTip, partialTick) != null) staffTip = eyePos;
            var shield = BarrierPlane.first(mc.level, player, staffTip, end, partialTick);
            end = advancing(staffTip, shield == null ? end : shield.point(), ageTicks(player, partialTick), BeamTiming.LIGHTNING);
            drawJudradjimElectricNetwork(lightningConsumer, mat, camPos, staffTip, end, rand, 255);
            poseStack.popPose();
        }
        bufferSource.endBatch(lightningType);
    }

    private static void renderVollzanbelPass(MultiBufferSource.BufferSource bufferSource, Minecraft mc,
                                             PoseStack poseStack, Vec3 camPos, float partialTick, boolean glowPass) {
        var renderType = glowPass
                ? com.frieren.magic.client.FrierenShaders.getVollzanbelHellfireGlowRenderType()
                : com.frieren.magic.client.FrierenShaders.getVollzanbelHellfireRenderType();
        com.frieren.magic.client.FrierenShaders.applyVollzanbelUniforms(glowPass ? 1.0f : 0.0f);
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        float fps = com.frieren.magic.ModConfig.VOLLZANBEL_ANIMATION_FPS.get().floatValue();
        double maxRange = com.frieren.magic.ModConfig.VOLLZANBEL_RANGE.get();
        float focusRadius = com.frieren.magic.ModConfig.VOLLZANBEL_FOCUS_RADIUS.get().floatValue();
        double halfAngleRad = Math.toRadians(com.frieren.magic.ModConfig.VOLLZANBEL_CONE_HALF_ANGLE.get());
        double tanHalfAngle = Math.tan(halfAngleRad);
        float pulseFreq = com.frieren.magic.ModConfig.VOLLZANBEL_PULSE_FREQUENCY_HZ.get().floatValue();
        float pulseScale = com.frieren.magic.ModConfig.VOLLZANBEL_PULSE_SCALE.get().floatValue();

        for (CasterEntry entry : collectActiveCasters(mc.level)) {
            if (!"vollzanbel".equals(entry.spellId())) continue;
            var caster = entry.entity();

            Vec3 eyePos = caster.getEyePosition(partialTick);
            Vec3 look = caster.getViewVector(partialTick).normalize();
            Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = look.cross(worldUp).normalize();
            Vec3 up = right.cross(look).normalize();

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            double handSign = (caster.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
            Vec3 start = eyePos.add(look.scale(1.65)).add(right.scale(handSign * 0.34)).add(up.scale(-0.14));
            if (BarrierPlane.first(mc.level, caster, eyePos, start, partialTick) != null) {
                poseStack.popPose();
                continue;
            }
            Vec3 end = advancing(start, clipBlockAndMob(mc.level, start, look, maxRange, caster),
                    ageTicks(caster, partialTick), BeamTiming.FIRE);
            double actualLen = start.distanceTo(end);

            if (!glowPass && com.frieren.magic.ModConfig.VOLLZANBEL_DEBUG_AXES.get()) {
                drawDebugOriginAxes(consumer, mat, start, camPos);
            }
            if (glowPass && com.frieren.magic.ModConfig.VOLLZANBEL_DEBUG_CONE.get()) {
                drawDebugConeWireframe(consumer, mat, start, look, right, up, actualLen, focusRadius, tanHalfAngle, camPos);
            }

            // Tiempo escalonado "en unos" (~12 fps)
            float rawSec = (float)ageTicks(caster, partialTick) / 20.0f;
            float steppedSec = (float) (Math.floor(rawSec * fps) / Math.max(fps, 1.0f));

            int ignition = (int)(225 * Mth.clamp(1.0 - ageTicks(caster, partialTick) / 5.0, 0.0, 1.0));
            drawFirePlumes(consumer, mat, start, look, right, up, actualLen, focusRadius,
                    (float)tanHalfAngle, steppedSec, pulseFreq, pulseScale, ignition, 250);

            poseStack.popPose();
        }
        for (ActiveVfx fx : ACTIVE_EFFECTS) {
            if (!"vollzanbel".equals(fx.spellId)) continue;
            Vec3 axis = fx.end.subtract(fx.start);
            if (axis.lengthSqr() < .001) continue;
            Vec3 look = axis.normalize();
            Vec3 right = look.cross(Math.abs(look.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
            float t = fx.ageTicks + partialTick;
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            drawFirePlumes(consumer, poseStack.last().pose(), fx.start, look, right, right.cross(look),
                    axis.length() * Math.min(1, t / BeamTiming.BURST_TICKS), focusRadius, (float)tanHalfAngle,
                    t / 20, pulseFreq, pulseScale, (int)(225 * Math.max(0, 1 - t / 5)),
                    (int)(235 * Mth.clamp((fx.durationTicks - t) / 4, 0, 1)));
            poseStack.popPose();
        }
        bufferSource.endBatch(renderType);
    }

    /**
     * Paso A de Vollzanbel: cono rojo plano de depuración desde el centro del círculo mágico,
     * con raycast que lo corta al chocar con bloque o mob, más wireframe del cono de daño.
     */
    private static void renderVollzanbelPasoADebugCone(MultiBufferSource.BufferSource bufferSource, Minecraft mc,
                                                        PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null) return;
        VertexConsumer consumer = bufferSource.getBuffer(FLAT_DEBUG_TYPE);

        double maxRange = com.frieren.magic.ModConfig.VOLLZANBEL_RANGE.get();
        float focusRadius = com.frieren.magic.ModConfig.VOLLZANBEL_FOCUS_RADIUS.get().floatValue();
        double halfAngleRad = Math.toRadians(com.frieren.magic.ModConfig.VOLLZANBEL_CONE_HALF_ANGLE.get());
        double tanHalfAngle = Math.tan(halfAngleRad);

        for (Player player : mc.level.players()) {
            String spellId = SUSTAINED_CASTS.get(player.getUUID());
            if (!"vollzanbel".equals(spellId) || !player.isUsingItem()) continue;

            Vec3 eyePos = player.getEyePosition(partialTick);
            Vec3 look = player.getViewVector(partialTick).normalize();
            Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = look.cross(worldUp).normalize();
            Vec3 up = right.cross(look).normalize();

            double handSign = (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
            Vec3 start = eyePos.add(look.scale(1.65)).add(right.scale(handSign * 0.34)).add(up.scale(-0.14));
            Vec3 end = clipBlockAndMob(mc.level, start, look, maxRange, player);
            double actualLen = start.distanceTo(end);

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            // Cono rojo sólido (malla 3D con culling deshabilitado por FLAT_DEBUG_TYPE)
            int axialSegs = 14;
            int radialSegs = 16;
            for (int s = 0; s < axialSegs; s++) {
                float t0 = (float) s / axialSegs;
                float t1 = (float) (s + 1) / axialSegs;
                double d0 = actualLen * t0;
                double d1 = actualLen * t1;
                float r0 = focusRadius + (float)(d0 * tanHalfAngle);
                float r1 = focusRadius + (float)(d1 * tanHalfAngle);
                Vec3 c0 = start.add(look.scale(d0));
                Vec3 c1 = start.add(look.scale(d1));
                for (int i = 0; i < radialSegs; i++) {
                    double a0 = 2.0 * Math.PI * i / radialSegs;
                    double a1 = 2.0 * Math.PI * (i + 1) / radialSegs;
                    Vec3 n0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
                    Vec3 n1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));
                    addQuad(consumer, mat,
                            c0.add(n0.scale(r0)), c1.add(n0.scale(r1)),
                            c1.add(n1.scale(r1)), c0.add(n1.scale(r0)),
                            200, 15, 15, 180);
                }
            }

            // Wireframe del cono de daño: eje central amarillo
            Vec3 axisEnd = start.add(look.scale(actualLen));
            float ww = 0.025f;
            addQuad(consumer, mat, start.add(right.scale(-ww)), start.add(right.scale(ww)),
                    axisEnd.add(right.scale(ww)), axisEnd.add(right.scale(-ww)), 255, 255, 60, 255);
            addQuad(consumer, mat, start.add(up.scale(-ww)), start.add(up.scale(ww)),
                    axisEnd.add(up.scale(ww)), axisEnd.add(up.scale(-ww)), 255, 255, 60, 255);
            // 4 aristas del cono
            for (int k = 0; k < 4; k++) {
                double ang = k * Math.PI * 0.5;
                Vec3 radial = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
                Vec3 a = start.add(radial.scale(focusRadius));
                Vec3 b = axisEnd.add(radial.scale(focusRadius + actualLen * tanHalfAngle));
                Vec3 side = radial.scale(ww);
                addQuad(consumer, mat, a.subtract(side), a.add(side), b.add(side), b.subtract(side), 255, 255, 60, 200);
            }
            // 4 anillos de sección
            for (int rr = 1; rr <= 4; rr++) {
                double d = actualLen * (rr / 4.0);
                float rad = (float)(focusRadius + d * tanHalfAngle);
                Vec3 c = start.add(look.scale(d));
                int ringSegs = 16;
                for (int i = 0; i < ringSegs; i++) {
                    double aa0 = 2.0 * Math.PI * i / ringSegs;
                    double aa1 = 2.0 * Math.PI * (i + 1) / ringSegs;
                    Vec3 p0 = c.add(right.scale(Math.cos(aa0) * rad)).add(up.scale(Math.sin(aa0) * rad));
                    Vec3 p1 = c.add(right.scale(Math.cos(aa1) * rad)).add(up.scale(Math.sin(aa1) * rad));
                    Vec3 perp = p1.subtract(p0).cross(look);
                    if (perp.lengthSqr() > 1e-8) perp = perp.normalize().scale(ww);
                    else perp = up.scale(ww);
                    addQuad(consumer, mat, p0.subtract(perp), p0.add(perp), p1.add(perp), p1.subtract(perp), 255, 255, 60, 180);
                }
            }

            poseStack.popPose();
        }
        bufferSource.endBatch(FLAT_DEBUG_TYPE);
    }

    private static void drawFirePlumes(VertexConsumer consumer, Matrix4f mat,
                                               Vec3 start, Vec3 look, Vec3 right, Vec3 up,
                                               double totalLen, float focusRadius, float tanHalfAngle,
                                               float steppedSec, float pulseFreq, float pulseScale,
                                               int ignition, int alpha) {
        if (totalLen < .05) return;
        for (int i = 0; i < SpellContours.PLUMES; i++) {
            Vec3 left = start, rightEdge = start;
            int seed = 12 + i * 21;
            for (int j = 0; j <= SpellContours.STEPS; j++) {
                float u = j / (float)SpellContours.STEPS;
                var strip = SpellContours.flame(i, u, totalLen, focusRadius, tanHalfAngle, steppedSec, pulseFreq, pulseScale);
                Vec3 middle = start.add(look.scale(strip.length())).add(right.scale(strip.x())).add(up.scale(strip.y()));
                Vec3 offset = right.scale(strip.dx()).add(up.scale(strip.dy()));
                Vec3 a = middle.subtract(offset), b = middle.add(offset);
                if (j > 0) {
                    float prev = (j-1) / (float)SpellContours.STEPS;
                    int band = i < 3 ? 240 : 110;
                    consumer.addVertex(mat, (float)left.x, (float)left.y, (float)left.z).setColor(ignition,band,seed,alpha).setUv(prev,0);
                    consumer.addVertex(mat, (float)a.x, (float)a.y, (float)a.z).setColor(ignition,band,seed,alpha).setUv(u,0);
                    consumer.addVertex(mat, (float)b.x, (float)b.y, (float)b.z).setColor(ignition,band,seed,alpha).setUv(u,1);
                    consumer.addVertex(mat, (float)rightEdge.x, (float)rightEdge.y, (float)rightEdge.z).setColor(ignition,band,seed,alpha).setUv(prev,1);
                }
                left = a;
                rightEdge = b;
            }
        }
    }

    private static void drawDebugConeWireframe(VertexConsumer consumer, Matrix4f mat,
                                               Vec3 start, Vec3 look, Vec3 right, Vec3 up,
                                               double totalLen, float focusRadius, double tanHalfAngle, Vec3 camPos) {
        if (totalLen < 0.2) return;
        Vec3 end = start.add(look.scale(totalLen));
        // Eje central blanco brillante (modo chispa r=255, b=255)
        drawBillboardBeamSegment(consumer, mat, start, end, camPos, 0.025f, 0.025f, 0f, 1f, 255, 255, 255, 255);

        // 4 aristas del cono + 4 aros de sección
        for (int k = 0; k < 4; k++) {
            double ang = k * Math.PI * 0.5;
            Vec3 radial = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
            Vec3 a = start.add(radial.scale(focusRadius));
            Vec3 b = end.add(radial.scale(focusRadius + totalLen * tanHalfAngle));
            drawBillboardBeamSegment(consumer, mat, a, b, camPos, 0.02f, 0.02f, 0f, 1f, 255, 255, 255, 220);
        }
        for (int r = 1; r <= 4; r++) {
            double d = totalLen * (r / 4.0);
            float rad = (float) (focusRadius + d * tanHalfAngle);
            Vec3 c = start.add(look.scale(d));
            int segs = 16;
            for (int i = 0; i < segs; i++) {
                double a0 = 2.0 * Math.PI * i / segs;
                double a1 = 2.0 * Math.PI * (i + 1) / segs;
                Vec3 p0 = c.add(right.scale(Math.cos(a0) * rad)).add(up.scale(Math.sin(a0) * rad));
                Vec3 p1 = c.add(right.scale(Math.cos(a1) * rad)).add(up.scale(Math.sin(a1) * rad));
                drawBillboardBeamSegment(consumer, mat, p0, p1, camPos, 0.018f, 0.018f, 0f, 1f, 255, 255, 255, 200);
            }
        }
    }

    /**
     * Draws Judradjim's anime-accurate electric discharge:
     * 1 central jagged bolt + 7 branched arcs erupting from the focus with sharp elbow turns redirecting to the target.
     */
    private static void drawJudradjimElectricNetwork(VertexConsumer consumer, Matrix4f mat, Vec3 camPos,
                                                     Vec3 start, Vec3 end, Random rand, int alpha) {
        if (start.distanceToSqr(end) < .01) return;
        // Thick main lightning trunk (blinding white core + wide violet aura, as before)
        drawBillboardLightning(consumer, mat, camPos, start, end, 16, 0.85f, 0.55f, 0.72f, rand, 215, 195, 255, alpha);

        Vec3 ab = end.subtract(start);
        double len = Math.max(ab.length(), 1.0);
        Vec3 fwd = ab.normalize();
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = fwd.cross(worldUp).normalize();
        Vec3 up = right.cross(fwd).normalize();

        // 7 branches erupting from the focus, shooting outward then snapping with sharp elbows toward the target
        for (int b = 0; b < 7; b++) {
            double ang = (2.0 * Math.PI * b / 7.0) + (rand.nextDouble() - 0.5) * 0.6;
            double spreadOut = Math.min(len * .33, 1.6 + rand.nextDouble() * 3.4);
            Vec3 outDir = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));

            // Elbow 1: shoots outward near the focus (12% - 28% along the beam)
            double elbow1Dist = len * (0.12 + rand.nextDouble() * 0.16);
            Vec3 elbow1 = start.add(fwd.scale(elbow1Dist)).add(outDir.scale(spreadOut));

            // Elbow 2: sharp turn mid-flight (45% - 68% along the beam), still offset then snapping inward
            double elbow2Dist = len * (0.45 + rand.nextDouble() * 0.23);
            double ang2 = ang + (rand.nextDouble() - 0.5) * 1.4;
            Vec3 elbow2 = start.add(fwd.scale(elbow2Dist)).add(
                    right.scale(Math.cos(ang2) * spreadOut * 0.75).add(up.scale(Math.sin(ang2) * spreadOut * 0.75))
            );

            Vec3 branchEnd = end.add(
                    (rand.nextDouble() - 0.5) * 1.4,
                    (rand.nextDouble() - 0.5) * 1.4,
                    (rand.nextDouble() - 0.5) * 1.4
            );

            float hw = 0.14f + rand.nextFloat() * 0.10f;
            int bAlpha = (int) (alpha * (0.78f + rand.nextFloat() * 0.22f));
            // Una sola cinta continua a lo largo de start -> elbow1 -> elbow2 -> branchEnd (cero cortes en los codos)
            int branchSegs = 16;
            Vec3[] bPts = new Vec3[branchSegs + 1];
            float[] bWidths = new float[branchSegs + 1];
            int[] br = new int[branchSegs + 1];
            int[] bg = new int[branchSegs + 1];
            int[] bb = new int[branchSegs + 1];
            int[] ba = new int[branchSegs + 1];
            for (int k = 0; k <= branchSegs; k++) {
                float u = (float) k / branchSegs;
                Vec3 basePt;
                float jit;
                if (u < 0.30f) {
                    float lt = u / 0.30f;
                    basePt = start.lerp(elbow1, lt);
                    jit = 0.32f * Mth.sin(lt * (float) Math.PI);
                    bWidths[k] = Mth.lerp(lt, 0.08f, hw);
                } else if (u < 0.65f) {
                    float lt = (u - 0.30f) / 0.35f;
                    basePt = elbow1.lerp(elbow2, lt);
                    jit = 0.68f * Mth.sin(lt * (float) Math.PI);
                    bWidths[k] = hw;
                } else {
                    float lt = (u - 0.65f) / 0.35f;
                    basePt = elbow2.lerp(branchEnd, lt);
                    jit = 0.58f * Mth.sin(lt * (float) Math.PI);
                    bWidths[k] = Mth.lerp(lt, hw, 0.10f);
                }
                bPts[k] = (k == 0 || k == branchSegs) ? basePt : basePt.add(
                        (rand.nextDouble() - 0.5) * jit,
                        (rand.nextDouble() - 0.5) * jit,
                        (rand.nextDouble() - 0.5) * jit
                );
                br[k] = (int) Mth.lerp(u, 185, 220);
                bg[k] = (int) Mth.lerp(u, 110, 185);
                bb[k] = 255;
                ba[k] = bAlpha;
            }
            drawContinuousRibbon(consumer, mat, bPts, bWidths, br, bg, bb, ba, camPos, false, 0.4f, 0.6f);
        }
    }

    private static final RenderType DEBRIS_TYPE =
            RenderType.entityTranslucent(ResourceLocation.withDefaultNamespace("textures/block/cobblestone.png"));

    private static void renderAllBlackHoles(MultiBufferSource.BufferSource bufferSource, Minecraft mc,
                                            PoseStack poseStack, Vec3 camPos, float partialTick) {
        var holes = getActiveBlackHoles(camPos, partialTick);
        if (holes.isEmpty()) return;

        float time = (mc.level != null ? mc.level.getGameTime() : 0L) + partialTick;

        // Black Hole & Supernova visuals are rendered by black_hole_post.fsh in FrierenBloomPipeline.
        // Here we render 3D tumbling absorbed block debris around each active Black Hole.
        VertexConsumer debrisConsumer = bufferSource.getBuffer(DEBRIS_TYPE);
        for (float[] info : holes) {
            Vec3 center = camPos.add(info[0], info[1], info[2]);
            float rs = info[3];
            float supernova = info[5];
            if (supernova > 0.01f) continue;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            drawOrbitingDebrisCubes(debrisConsumer, poseStack, center, rs, time);
            poseStack.popPose();
        }
        bufferSource.endBatch(DEBRIS_TYPE);
    }

    private static void drawBlackHoleBillboardAndDisk(VertexConsumer consumer, Matrix4f mat,
                                                      Vec3 center, Vec3 camPos, float radius, int alpha) {
        Vec3 toCam = camPos.subtract(center);
        if (toCam.lengthSqr() < 1e-4) toCam = new Vec3(0, 0, 1);
        Vec3 fwd = toCam.normalize();
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = worldUp.cross(fwd).normalize().scale(radius);
        Vec3 up = fwd.cross(right).normalize().scale(radius);

        Vec3 b0 = center.subtract(right).subtract(up);
        Vec3 b1 = center.add(right).subtract(up);
        Vec3 b2 = center.add(right).add(up);
        Vec3 b3 = center.subtract(right).add(up);

        consumer.addVertex(mat, (float) b0.x, (float) b0.y, (float) b0.z).setColor(255, 220, 180, alpha).setUv(0.0f, 0.0f);
        consumer.addVertex(mat, (float) b1.x, (float) b1.y, (float) b1.z).setColor(255, 220, 180, alpha).setUv(1.0f, 0.0f);
        consumer.addVertex(mat, (float) b2.x, (float) b2.y, (float) b2.z).setColor(255, 220, 180, alpha).setUv(1.0f, 1.0f);
        consumer.addVertex(mat, (float) b3.x, (float) b3.y, (float) b3.z).setColor(255, 220, 180, alpha).setUv(0.0f, 1.0f);
    }

    private static void drawOrbitingDebrisCubes(VertexConsumer consumer, PoseStack poseStack, Vec3 center, float rs, float time) {
        int count = 26;
        float maxOrbit = 3.5f + rs * 4.5f;
        float minOrbit = 0.85f + rs * 1.15f;
        for (int i = 0; i < count; i++) {
            float seed = i * 17.31f;
            float cycle = ((time * (0.0020f + (i % 4) * 0.0005f)) + (i / (float) count)) % 1.0f;
            float orbitR = Mth.lerp(cycle, maxOrbit, minOrbit);
            float orbitScale = 1.0f / (1.0f + rs * 0.55f);
            float angle = time * (0.0085f + (1.0f - cycle) * 0.0045f) * orbitScale + seed;
            float tiltY = Mth.sin(angle * 0.7f + seed) * (0.55f + rs * 0.45f) + (i % 3 - 1) * 0.45f;
            Vec3 pos = center.add(Math.cos(angle) * orbitR, tiltY, Math.sin(angle) * orbitR);

            float cubeHalf = (0.16f + (i % 3) * 0.09f) * (1.0f - cycle * 0.50f);
            int alpha = (int) (245 * Math.min(1.0f, (1.0f - cycle) * 2.5f));
            if (alpha <= 8) continue;

            // Varied terrain block tints (stone, dirt, deepslate, mossy)
            int r, g, b;
            switch (i % 4) {
                case 0 -> { r = 135; g = 135; b = 138; } // Stone
                case 1 -> { r = 130; g = 96;  b = 70;  } // Dirt
                case 2 -> { r = 88;  g = 128; b = 68;  } // Grass/Moss
                default -> { r = 82; g = 84;  b = 92;  } // Deepslate
            }

            poseStack.pushPose();
            poseStack.translate(pos.x, pos.y, pos.z);
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(time * (0.45f + (i % 3) * 0.28f) + seed * 10.0f));
            poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(time * (0.38f + (i % 4) * 0.22f) + seed * 7.0f));
            drawShadedCube3D(consumer, poseStack.last().pose(), cubeHalf, r, g, b, alpha);
            poseStack.popPose();
        }
    }

    private static void drawShadedCube3D(VertexConsumer consumer, Matrix4f mat, float s,
                                         int r, int g, int b, int a) {
        Vec3 p000 = new Vec3(-s, -s, -s), p100 = new Vec3(s, -s, -s), p110 = new Vec3(s, s, -s), p010 = new Vec3(-s, s, -s);
        Vec3 p001 = new Vec3(-s, -s, s), p101 = new Vec3(s, -s, s), p111 = new Vec3(s, s, s), p011 = new Vec3(-s, s, s);
        // Directional face shading so cubes look crisp and 3D
        addQuad(consumer, mat, p010, p110, p111, p011, r, g, b, a); // Top (100%)
        addQuad(consumer, mat, p000, p100, p110, p010, (int)(r*0.82f), (int)(g*0.82f), (int)(b*0.82f), a); // North
        addQuad(consumer, mat, p101, p001, p011, p111, (int)(r*0.82f), (int)(g*0.82f), (int)(b*0.82f), a); // South
        addQuad(consumer, mat, p001, p000, p010, p011, (int)(r*0.68f), (int)(g*0.68f), (int)(b*0.68f), a); // West
        addQuad(consumer, mat, p100, p101, p111, p110, (int)(r*0.68f), (int)(g*0.68f), (int)(b*0.68f), a); // East
        addQuad(consumer, mat, p001, p101, p100, p000, (int)(r*0.52f), (int)(g*0.52f), (int)(b*0.52f), a); // Bottom
    }

    private static void drawSmallCube3D(VertexConsumer consumer, Matrix4f mat, Vec3 c, float s,
                                        int r, int g, int b, int a) {
        Vec3 p000 = c.add(-s, -s, -s), p100 = c.add(s, -s, -s), p110 = c.add(s, s, -s), p010 = c.add(-s, s, -s);
        Vec3 p001 = c.add(-s, -s, s), p101 = c.add(s, -s, s), p111 = c.add(s, s, s), p011 = c.add(-s, s, s);
        addQuad(consumer, mat, p000, p100, p110, p010, r, g, b, a);
        addQuad(consumer, mat, p101, p001, p011, p111, r, g, b, a);
        addQuad(consumer, mat, p001, p000, p010, p011, r, g, b, a);
        addQuad(consumer, mat, p100, p101, p111, p110, r, g, b, a);
        addQuad(consumer, mat, p010, p110, p111, p011, r, g, b, a);
        addQuad(consumer, mat, p001, p101, p100, p000, r, g, b, a);
    }

    private static void drawSorganeilFigure8Bands(VertexConsumer consumer, Matrix4f mat,
                                                  Vec3 basePos, float radius, float progress,
                                                  int alpha, boolean shaderMode) {
        Vec3 center = basePos.add(0, 1.05, 0);
        // Completely stationary (does NOT spin, matching the anime reference!)
        int steps = 72;
        float halfWidth = shaderMode ? 0.045f : 0.032f;
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

        // Two clean, thin, stationary luminous golden oval bands crossing in an X / figure-8 around the torso
        for (int band = 0; band < 2; band++) {
            float tiltAngle = (band == 0 ? 0.52f : -0.52f);
            float yawOffset = band * 0.45f;
            Vec3 prev = null;

            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                float theta = t * (float) (Math.PI * 2.0);
                double xLocal = Math.cos(theta + yawOffset) * radius * 1.12;
                double zLocal = Math.sin(theta + yawOffset) * radius * 1.12;
                double yLocal = Math.sin(theta) * Math.sin(tiltAngle) * radius * 0.85;
                Vec3 pt = center.add(xLocal, yLocal, zLocal);

                if (prev != null) {
                    if (shaderMode) {
                        drawBillboardBeamSegment(consumer, mat, prev, pt, camPos, halfWidth, halfWidth,
                                (float) (i - 1) / steps, t, 255, 232, 130, alpha);
                    } else {
                        drawRibbonSegment3D(consumer, mat, prev, pt, halfWidth, 255, 225, 110, alpha);
                    }
                }
                prev = pt;
            }
        }
    }

    private static void drawShaderBeamPlanes(VertexConsumer consumer, Matrix4f mat,
                                             Vec3 start, Vec3 end, Vec3 look, float halfWidth,
                                             int r, int g, int b, int a) {
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        // 4 intersecting radial planes so the shader's soft plasma core & sparkle edge looks 3D from every angle
        for (int p = 0; p < 4; p++) {
            double ang = p * (Math.PI / 4.0);
            Vec3 offset = right.scale(Math.cos(ang) * halfWidth).add(up.scale(Math.sin(ang) * halfWidth));
            Vec3 s0 = start.subtract(offset);
            Vec3 s1 = start.add(offset);
            Vec3 e1 = end.add(offset);
            Vec3 e0 = end.subtract(offset);

            consumer.addVertex(mat, (float) s0.x, (float) s0.y, (float) s0.z).setColor(r, g, b, a).setUv(0.0f, 0.0f);
            consumer.addVertex(mat, (float) s1.x, (float) s1.y, (float) s1.z).setColor(r, g, b, a).setUv(0.0f, 1.0f);
            consumer.addVertex(mat, (float) e1.x, (float) e1.y, (float) e1.z).setColor(r, g, b, a).setUv(1.0f, 1.0f);
            consumer.addVertex(mat, (float) e0.x, (float) e0.y, (float) e0.z).setColor(r, g, b, a).setUv(1.0f, 0.0f);
        }
    }

    private static void renderSustainedPass(VertexConsumer consumer, Minecraft mc, PoseStack poseStack,
                                            Vec3 camPos, float partialTick, boolean additive) {
        if (mc.level == null) return;
        for (CasterEntry entry : collectActiveCasters(mc.level)) {
            String spellId = entry.spellId();
            var caster = entry.entity();
            if (spellId.startsWith("zoltraak")) {
                Vec3 eyePos = caster.getEyePosition(partialTick);
                Vec3 look = caster.getViewVector(partialTick).normalize();
                float age = caster.tickCount + partialTick;

                poseStack.pushPose();
                poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                Matrix4f mat = poseStack.last().pose();

                if ("zoltraak_rapid".equals(spellId) || "zoltraak_large".equals(spellId)) {
                    // Rapid usa círculos emergentes; Large usa WHITE_ADDITIVE_TYPE en renderZoltraakLargeExtrasPass
                } else {
                    // Single: solo destello limpio en el impacto (sin bola en el origen)
                    if (additive) {
                        double range = com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_RANGE.get();
                        Vec3 reach = eyePos.add(look.scale(range));
                        Vec3 end = beamPath(caster, look, range, partialTick, false).end();
                        if (end.distanceToSqr(reach) > 0.05 && getSingleCircleCenter(caster, partialTick).distanceTo(end)
                                <= BeamTiming.front(range + 2, ageTicks(caster, partialTick), BeamTiming.SINGLE)
                                && ageTicks(caster, partialTick) >= 3) {
                            float impactPulse = 0.75f + 0.25f * Mth.sin(age * 1.8f);
                            drawOrientedRing3D(consumer, mat, end.subtract(look.scale(0.08)), look,
                                    0.48f * impactPulse, 0.14f, 20, 255, 255, 255, 220);
                        }
                    }
                }

                poseStack.popPose();
            }
        }
    }

    /**
     * Anime-accurate Zoltraak continuous beam:
     * Pure-white blinding core, electric pale-cyan inner sheath, wide sky-blue outer bloom,
     * muzzle shockwave rings at the magic circle, helical mana arcs, and impact starburst.
     */
    private static void renderAnimeZoltraakBeam(VertexConsumer consumer, Matrix4f mat,
                                                Vec3 start, Vec3 end, Vec3 look, float age, boolean additive) {
        double len = start.distanceTo(end);
        if (len < 0.2) return;

        float pulse = 0.92f + 0.08f * Mth.sin(age * 1.4f);
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        if (!additive) {
            // Blinding pure-white core cylinder
            drawBeamCylinder3D(consumer, mat, start, end, right, up, 0.105f * pulse, 12,
                    255, 255, 255, 255);
            // Pale cyan inner sheath
            drawBeamCylinder3D(consumer, mat, start, end, right, up, 0.22f * pulse, 14,
                    125, 240, 255, 195);
        } else {
            // Additive outer sky-blue bloom
            drawBeamCylinder3D(consumer, mat, start, end, right, up, 0.44f * pulse, 14,
                    56, 189, 248, 135);
            // Intense white-cyan core glow
            drawBeamCylinder3D(consumer, mat, start, end, right, up, 0.16f * pulse, 10,
                    230, 250, 255, 220);

            // 3 tight helical mana arcs spiraling along the full beam
            int arcSteps = Math.min(48, Math.max(12, (int) (len * 1.5)));
            for (int a = 0; a < 3; a++) {
                float baseAng = age * 0.45f + a * (float) (Math.PI * 2.0 / 3.0);
                Vec3 prev = null;
                for (int i = 0; i <= arcSteps; i++) {
                    float t = (float) i / arcSteps;
                    float spiralR = 0.26f + 0.08f * Mth.sin(t * 14.0f - age * 0.6f);
                    float ang = baseAng + t * (float) (len * 0.9);
                    Vec3 pt = start.lerp(end, t)
                            .add(right.scale(Math.cos(ang) * spiralR))
                            .add(up.scale(Math.sin(ang) * spiralR));
                    if (prev != null) {
                        drawRibbonSegment3D(consumer, mat, prev, pt, 0.045f, 175, 245, 255, 210);
                    }
                    prev = pt;
                }
            }
        }

        // Muzzle shockwave rings emerging from the casting circle
        for (int r = 0; r < 3; r++) {
            float phase = ((age * 0.14f) + r / 3.0f) % 1.0f;
            Vec3 ringPos = start.add(look.scale(phase * 1.8));
            float ringR = 0.30f + phase * 0.55f;
            int alpha = (int) (210 * (1.0f - phase));
            drawOrientedRing3D(consumer, mat, ringPos, look, ringR, 0.08f, 18,
                    160, 245, 255, alpha);
        }

        // Impact starburst & shockwave ring at the hit point
        float impactPulse = 0.65f + 0.35f * Mth.sin(age * 1.8f);
        drawOrientedRing3D(consumer, mat, end.subtract(look.scale(0.1)), look,
                0.55f * impactPulse, 0.22f, 20, 150, 240, 255, 220);
        drawRing3D(consumer, mat, end, 0.85f * impactPulse, 0.18f, 20, 210, 250, 255, 190);
    }

    /**
     * Anime-accurate Vollzanbel continuous hellfire torrent:
     * Roaring expanding cone of blinding orange-white flames & liquid magma.
     */
    private static void renderSustainedVollzanbelStream(VertexConsumer consumer, Matrix4f mat,
                                                        Vec3 start, Vec3 end, Vec3 look, float age, boolean additive) {
        double len = start.distanceTo(end);
        if (len < 0.2) return;

        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        int slices = 10;
        for (int s = 0; s < slices; s++) {
            float t0 = (float) s / slices;
            float t1 = (float) (s + 1) / slices;
            Vec3 p0 = start.lerp(end, t0);
            Vec3 p1 = start.lerp(end, t1);
            float rad0 = 0.22f + t0 * 1.25f;
            float rad1 = 0.22f + t1 * 1.25f;

            int r = 255;
            int g = additive ? (int) (215 - t0 * 110) : (int) (135 - t0 * 80);
            int b = additive ? (int) (95 - t0 * 75) : 20;
            int alpha = (int) ((additive ? 150 : 195) * (1.0f - t0 * 0.55f));

            drawConeSlice3D(consumer, mat, p0, p1, right, up, rad0, rad1, 12, r, g, b, alpha);
        }

        // Swirling magma ribbons along the stream
        int steps = 18;
        for (int rib = 0; rib < 3; rib++) {
            float baseAng = age * 0.35f + rib * (float) (Math.PI * 2.0 / 3.0);
            Vec3 prev = null;
            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                float r = 0.25f + t * 1.15f;
                float ang = baseAng + t * 8.0f;
                Vec3 pt = start.lerp(end, t)
                        .add(right.scale(Math.cos(ang) * r))
                        .add(up.scale(Math.sin(ang) * r));
                if (prev != null) {
                    drawRibbonSegment3D(consumer, mat, prev, pt, 0.14f, 255, 190, 60, 200);
                }
                prev = pt;
            }
        }
    }

    private static void drawBeamCylinder3D(VertexConsumer consumer, Matrix4f mat, Vec3 start, Vec3 end,
                                           Vec3 right, Vec3 up, float radius, int sides,
                                           int r, int g, int b, int alpha) {
        drawConeSlice3D(consumer, mat, start, end, right, up, radius, radius, sides, r, g, b, alpha);
    }

    private static void drawConeSlice3D(VertexConsumer consumer, Matrix4f mat, Vec3 p0, Vec3 p1,
                                        Vec3 right, Vec3 up, float r0, float r1, int sides,
                                        int r, int g, int b, int alpha) {
        for (int i = 0; i < sides; i++) {
            double a0 = 2.0 * Math.PI * i / sides;
            double a1 = 2.0 * Math.PI * (i + 1) / sides;
            Vec3 dir0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
            Vec3 dir1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));

            Vec3 v00 = p0.add(dir0.scale(r0));
            Vec3 v01 = p0.add(dir1.scale(r0));
            Vec3 v11 = p1.add(dir1.scale(r1));
            Vec3 v10 = p1.add(dir0.scale(r1));

            addQuad(consumer, mat, v00, v01, v11, v10, r, g, b, alpha);
        }
    }

    private static void renderAllPass(VertexConsumer consumer, PoseStack poseStack, Vec3 camPos,
                                      float partialTick, boolean additive) {
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            // These have their own shader passes. A second generic dome obscures the hit.
            if (vfx.spellId.startsWith("barrier_hit_") || "zoltraak_rapid_circle".equals(vfx.spellId)
                    || "zoltraak_large_retract".equals(vfx.spellId)) continue;
            float age = vfx.ageTicks + partialTick;
            float progress = Mth.clamp(age / vfx.durationTicks, 0.0f, 1.0f);
            float fade = 1.0f - progress;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            switch (vfx.spellId) {
                case "judradjim", "judradjim_impact" -> renderJudradjim(consumer, mat, vfx, progress, fade, additive);
                case "zoltraak_large" -> renderZoltraakLargeVfx(consumer, mat, vfx, progress, fade, additive);
                case "zoltraak_large_sparks" -> renderZoltraakLargeImpactSparks(consumer, mat, vfx, progress, fade, additive);
                case "textile_cleansing" -> renderCleansingSpiral(consumer, mat, vfx, progress, fade, additive);
                case "lost_accessories" -> {
                    if (additive && com.frieren.magic.client.FrierenShaders.spellMaterial() == null) {
                        drawRibbonSegment3D(consumer, mat, vfx.end, vfx.end.add(0, 2.8, 0),
                                0.08f, 134, 255, 231, (int) (210 * fade));
                        drawRibbonSegment3D(consumer, mat, vfx.start.lerp(vfx.end, 0.09), vfx.end,
                                0.025f, 134, 255, 231, (int) (90 * fade));
                    }
                }
                case "staff_repair" -> {
                    if (com.frieren.magic.client.FrierenShaders.spellMaterial() == null)
                        renderManaPulseDome(consumer, mat, vfx.start, vfx.radius, progress, fade, 255, 183, 92, additive);
                }
                case "zoltraak_single_impact", "zoltraak_rapid_impact" -> renderZoltraakImpact(consumer, mat, vfx, progress, fade, additive);
                case "vollzanbel_impact" -> renderVollzanbelImpact(consumer, mat, vfx, progress, fade, additive);
                case "vollzanbel", "reelseiden", "waldgose", "sorganeil", "black_hole",
                        "daosdorg", "medrozobalt", "nephtear_spear" -> { /* Rendered cleanly via custom GLSL / dedicated cel passes */ }
                case "nephtear_impact" -> renderNephtearImpact(consumer, mat, vfx, progress, fade, additive);
                case "bargland" -> renderBargland(consumer, mat, vfx, progress, fade, additive);
                case "jilwer" -> renderJilwer(consumer, mat, vfx, progress, fade, additive);
                case "himmelsnacht" -> renderHimmelsnacht(consumer, mat, vfx, progress, fade, additive);
                case "goldenherz" -> renderGoldenherz(consumer, mat, vfx, progress, fade, additive);
                case "flower_bed" -> {
                    if (com.frieren.magic.client.FrierenShaders.spellMaterial() == null)
                        renderManaPulseDome(consumer, mat, vfx.start, vfx.radius, progress, fade, 255, 160, 210, additive);
                }
                case "bronze_cleansing", "rust_clean" -> renderManaPulseDome(consumer, mat, vfx.start, vfx.radius, progress, fade, 255, 195, 90, additive);
                case "mimic_detection" -> renderManaPulseDome(consumer, mat, vfx.start, vfx.radius, progress, fade, 235, 75, 75, additive);
                case "see_through" -> {
                    if (additive) {
                        float wave = Math.min(1, progress / 0.82f);
                        int opacity = (int) (162 * Math.min(1, fade / 0.18f));
                        drawRing3D(consumer, mat, vfx.start.add(0, 0.22, 0), vfx.radius * wave,
                                0.12f, 96, 123, 236, 255, opacity);
                        if (wave > 0.06f) drawRing3D(consumer, mat, vfx.start.add(0, 1.05, 0),
                                vfx.radius * (wave - 0.06f), 0.05f, 96, 190, 245, 255, opacity / 2);
                    }
                }
                default -> renderManaPulseDome(consumer, mat, vfx.start, vfx.radius, progress, fade, 160, 220, 255, additive);
            }

            poseStack.popPose();
        }
    }

    // =========================================================================
    // 1. JUDRADJIM (Cataclysmic Lightning) - Ground shockwave rings (bolts use custom GLSL shader)
    // =========================================================================
    private static void renderJudradjim(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                        float progress, float fade, boolean additive) {
        int alpha = (int) (240 * fade);
        if (alpha <= 4) return;

        if ("judradjim_impact".equals(vfx.spellId)) {
            if (!additive) return;
            Random rng = new Random(vfx.seed);
            for (int i = 0; i < 22; i++) {
                double a = i * 2.39996;
                Vec3 dir = new Vec3(Math.cos(a), rng.nextDouble() * 1.4, Math.sin(a)).normalize();
                double reach = vfx.radius * (.45 + rng.nextDouble() * .55) * Math.sqrt(progress);
                Vec3 tip = vfx.end.add(dir.scale(reach));
                Vec3 base = vfx.end.add(dir.scale(reach * progress));
                drawRibbonSegment3D(consumer, mat, base, tip, .16f * fade, 158, 69, 255, alpha);
                drawRibbonSegment3D(consumer, mat, base, tip, .05f * fade, 250, 229, 255, alpha);
            }
        } else {
            if (progress * vfx.durationTicks < BeamTiming.BURST_TICKS) return;
            progress = (progress * vfx.durationTicks - BeamTiming.BURST_TICKS) / Math.max(1, vfx.durationTicks - BeamTiming.BURST_TICKS);
        }
        // Expanding electric impact rings at target
        float impactRadius = vfx.radius * (0.25f + progress * 0.95f);
        drawRing3D(consumer, mat, vfx.end.add(0, 0.15, 0), impactRadius, 0.45f, 24,
                190, 175, 255, alpha);
        drawRing3D(consumer, mat, vfx.end.add(0, 0.7 + progress * 2.0, 0), impactRadius * 0.65f, 0.28f, 20,
                235, 240, 255, (int) (alpha * 0.85f));
    }

    // =========================================================================
    // 1B. VOLLZANBEL IMPACT (Fragmentos oscuros con caras rojas + brasas)
    // =========================================================================
    private static void renderVollzanbelImpact(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                               float progress, float fade, boolean additive) {
        Random rand = new Random(vfx.seed);
        int alpha = (int) (245 * fade);
        if (alpha <= 6) return;

        // Fragmentos cúbicos oscuros saliendo disparados (como en los frames 03-06 del anime)
        int fragCount = 16;
        for (int i = 0; i < fragCount; i++) {
            double yaw = rand.nextDouble() * Math.PI * 2.0;
            double pitch = (rand.nextDouble() - 0.15) * Math.PI * 0.75;
            double speed = 2.5 + rand.nextDouble() * 5.5;
            double dist = speed * progress;
            Vec3 pos = vfx.end.add(
                    Math.cos(yaw) * Math.cos(pitch) * dist,
                    Math.sin(pitch) * dist - progress * progress * 1.4,
                    Math.sin(yaw) * Math.cos(pitch) * dist
            );
            float size = (0.16f + rand.nextFloat() * 0.22f) * (1.0f - progress * 0.35f);
            if (!additive) {
                drawSmallCube3D(consumer, mat, pos, size, 16, 4, 10, alpha);
            } else if (i % 2 == 0) {
                drawSmallCube3D(consumer, mat, pos, size * 0.72f, 255, 42, 58, (int) (alpha * 0.75f));
            }
        }

        // Brasas escarlata ascendentes
        if (additive) {
            int emberCount = 14;
            for (int i = 0; i < emberCount; i++) {
                double offX = (rand.nextDouble() - 0.5) * vfx.radius * 1.4;
                double offZ = (rand.nextDouble() - 0.5) * vfx.radius * 1.4;
                double rise = progress * (3.0 + rand.nextDouble() * 4.5);
                Vec3 pos = vfx.end.add(offX, rise, offZ);
                drawSmallCube3D(consumer, mat, pos, 0.055f, 255, 69, 12, alpha);
            }
        }
    }

    // =========================================================================
    // 2. REELSEIDEN (Übel's Spatial Cleave) - 3 intersecting 3D crescent slashes
    // =========================================================================
    private static void renderReelseiden(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                         float progress, float fade, boolean additive) {
        Vec3 look = vfx.end.subtract(vfx.start);
        if (look.lengthSqr() < 1e-4) look = new Vec3(0, 0, 1);
        look = look.normalize();

        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        Vec3 center = vfx.start.add(look.scale(vfx.radius * 0.55));
        float slashR = vfx.radius * (0.5f + progress * 0.65f);
        int alpha = (int) (245 * fade);
        if (alpha <= 4) return;

        int r = additive ? 210 : 40;
        int g = 255;
        int b = additive ? 255 : 230;

        for (int arc = 0; arc < 3; arc++) {
            float angle = arc * (float) (Math.PI / 3.0) + 0.35f;
            Vec3 planeU = look;
            Vec3 planeV = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))).normalize();
            drawCrescentSlash3D(consumer, mat, center, planeU, planeV, slashR,
                    additive ? 0.16f : 0.28f, r, g, b, alpha);
        }
    }

    // =========================================================================
    // 3. WALDGOSE (Denken's Gale Tornado) - 3D spinning wind funnel + rings
    // =========================================================================
    private static void renderWaldgose(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                       float progress, float fade, boolean additive) {
        Vec3 dir = vfx.end.subtract(vfx.start);
        double len = dir.length();
        if (len < 0.2) return;
        Vec3 fwd = dir.normalize();
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = fwd.cross(worldUp).normalize();
        Vec3 up = right.cross(fwd).normalize();

        int alpha = (int) (200 * fade);
        if (alpha <= 4) return;

        float spin = progress * 14.0f;
        int ribbonCount = 4;
        int steps = 24;

        for (int rib = 0; rib < ribbonCount; rib++) {
            float baseAng = spin + rib * (float) (Math.PI * 2.0 / ribbonCount);
            Vec3 prev = null;
            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                double dist = t * len;
                float funnelR = 0.35f + t * vfx.radius;
                float ang = baseAng + t * 10.0f;
                Vec3 pt = vfx.start.add(fwd.scale(dist))
                        .add(right.scale(Math.cos(ang) * funnelR))
                        .add(up.scale(Math.sin(ang) * funnelR));

                if (prev != null) {
                    int segAlpha = (int) (alpha * (1.0f - t * 0.5f));
                    drawRibbonSegment3D(consumer, mat, prev, pt, additive ? 0.12f : 0.22f,
                            additive ? 210 : 120, 255, additive ? 245 : 200, segAlpha);
                }
                prev = pt;
            }
        }
    }

    // =========================================================================
    // 4. BARGLAND (Richter's Tectonic Rupture) - 3D erupting stone/magma spikes
    // =========================================================================
    private static void renderBargland(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                       float progress, float fade, boolean additive) {
        Random rand = new Random(vfx.seed);
        // Fast erupt up, hold briefly, then sink/fade
        float erupt = progress < 0.25f ? (progress / 0.25f) : (1.0f - (progress - 0.25f) / 0.75f);
        float heightScale = Mth.clamp(erupt, 0.0f, 1.0f);
        int alpha = (int) (235 * Math.min(1.0f, fade * 1.4f));
        if (alpha <= 4 || heightScale <= 0.02f) return;

        int spikeCount = 12;
        for (int i = 0; i < spikeCount; i++) {
            double ang = (2.0 * Math.PI * i / spikeCount) + rand.nextDouble() * 0.35;
            double dist = (0.35 + rand.nextDouble() * 0.65) * vfx.radius;
            Vec3 base = vfx.end.add(Math.cos(ang) * dist, -0.2, Math.sin(ang) * dist);
            float h = (2.2f + rand.nextFloat() * 2.4f) * heightScale;
            float baseR = 0.42f + rand.nextFloat() * 0.25f;
            Vec3 tip = base.add(Math.cos(ang) * 0.6, h, Math.sin(ang) * 0.6);

            int r = additive ? 255 : 165;
            int g = additive ? 160 : 105;
            int b = additive ? 60 : 55;
            drawConeSpike3D(consumer, mat, base, tip, baseR, r, g, b, alpha);
        }

        // Glowing tectonic fissure ring at base
        drawRing3D(consumer, mat, vfx.end.add(0, 0.1, 0), vfx.radius * (0.6f + progress * 0.4f), 0.35f, 24,
                255, 145, 40, alpha);
    }

    // =========================================================================
    // 5. SORGANEIL (Wirbel's Binding Curse) - Glowing GOLDEN figure-8 bands
    // =========================================================================
    private static void renderSorganeil(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                        float progress, float fade, boolean additive) {
        int alpha = (int) (210 * Math.min(1.0f, fade * 1.5f));
        if (alpha <= 4) return;
        drawSorganeilFigure8Bands(consumer, mat, vfx.end, vfx.radius, progress, alpha, false);
    }

    // =========================================================================
    // 6. JILWER (Laufen's High-Speed Dash) - 3D sonic-boom cones & speed rings
    // =========================================================================
    private static void renderJilwer(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                     float progress, float fade, boolean additive) {
        Vec3 dir = vfx.end.subtract(vfx.start);
        if (dir.lengthSqr() < 1e-4) dir = new Vec3(0, 0, 1);
        Vec3 fwd = dir.normalize();

        int alpha = (int) (220 * fade);
        if (alpha <= 4) return;

        boolean trails = com.frieren.magic.client.FrierenShaders.spellMaterial() != null;
        if (trails && !additive) return;
        for (int i = 0; i < (trails ? 2 : 4); i++) {
            Vec3 ringPos = vfx.start.add(fwd.scale(i * (trails ? 3.4 : 1.1)));
            float ringR = 0.55f + i * 0.18f + progress * 0.4f;
            drawOrientedRing3D(consumer, mat, ringPos, fwd, ringR, 0.12f, 18,
                    150, 240, 255, (int) (alpha * (1.0f - i * 0.15f)));
        }
    }

    // =========================================================================
    // 7. HIMMELSNACHT (Sacred Light) - 3D descending golden pillars + halo rings
    // =========================================================================
    private static void renderHimmelsnacht(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                           float progress, float fade, boolean additive) {
        int alpha = (int) (220 * fade);
        if (alpha <= 4) return;

        // Central sacred light pillar
        drawPillar3D(consumer, mat, vfx.start, 1.2f * (1.0f - progress * 0.3f), 16.0f, 16,
                255, 240, 175, (int) (alpha * 0.85f));

        // 6 outer pillars in a circle
        for (int i = 0; i < 6; i++) {
            double ang = (2.0 * Math.PI * i / 6.0) + progress * 1.2;
            Vec3 pPos = vfx.start.add(Math.cos(ang) * vfx.radius * 0.75, 0, Math.sin(ang) * vfx.radius * 0.75);
            drawPillar3D(consumer, mat, pPos, 0.35f, 12.0f, 10,
                    255, 225, 130, (int) (alpha * 0.65f));
        }

        // Expanding ground halo ring
        drawRing3D(consumer, mat, vfx.start.add(0, 0.15, 0), vfx.radius * (0.3f + progress * 0.85f), 0.32f, 28,
                255, 235, 150, alpha);
    }

    // =========================================================================
    // 8. GOLDENHERZ (Heiter's Healing) - 3D rising golden-emerald double helix
    // =========================================================================
    private static void renderGoldenherz(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                         float progress, float fade, boolean additive) {
        int alpha = (int) (225 * fade);
        if (alpha <= 4) return;

        float spin = progress * 10.0f;
        int steps = 20;
        for (int h = 0; h < 2; h++) {
            float offset = h * (float) Math.PI;
            Vec3 prev = null;
            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                float ang = offset + spin + t * 8.0f;
                float r = 1.15f * (1.0f - t * 0.35f);
                Vec3 pt = vfx.start.add(Math.cos(ang) * r, t * 2.8 + progress * 0.8, Math.sin(ang) * r);
                if (prev != null) {
                    int cr = h == 0 ? 255 : 130;
                    int cg = h == 0 ? 225 : 255;
                    int cb = h == 0 ? 110 : 155;
                    drawRibbonSegment3D(consumer, mat, prev, pt, 0.09f, cr, cg, cb, alpha);
                }
                prev = pt;
            }
        }

        drawRing3D(consumer, mat, vfx.start.add(0, 0.15 + progress * 1.5, 0),
                vfx.radius * 0.45f * (0.7f + progress * 0.5f), 0.18f, 22,
                255, 230, 130, alpha);
    }

    // =========================================================================
    // 9. MANA PULSE DOME (Folk & Detection spells)
    // =========================================================================
    private static void renderManaPulseDome(VertexConsumer consumer, Matrix4f mat, Vec3 center,
                                            float maxRadius, float progress, float fade,
                                            int r, int g, int b, boolean additive) {
        int alpha = (int) ((additive ? 160 : 195) * fade);
        if (alpha <= 4) return;

        float currentR = maxRadius * (0.15f + progress * 0.85f);
        drawRing3D(consumer, mat, center.add(0, 0.12, 0), currentR, 0.25f, 28, r, g, b, alpha);
        drawRing3D(consumer, mat, center.add(0, 0.8 + progress * 1.4, 0), currentR * 0.72f, 0.16f, 24, r, g, b, (int) (alpha * 0.75f));
    }

    // =========================================================================
    // 3D GEOMETRY HELPERS
    // =========================================================================
    private static void drawLightningBolt3D(VertexConsumer consumer, Matrix4f mat, Vec3 start, Vec3 end,
                                            int segments, float jitter, float width, Random rand,
                                            int r, int g, int b, int alpha) {
        Vec3 dir = end.subtract(start);
        Vec3 step = dir.scale(1.0 / segments);
        Vec3 prev = start;

        for (int i = 1; i <= segments; i++) {
            Vec3 cur = (i == segments)
                    ? end
                    : start.add(step.scale(i)).add(
                            (rand.nextDouble() - 0.5) * jitter,
                            (rand.nextDouble() - 0.5) * jitter,
                            (rand.nextDouble() - 0.5) * jitter
                    );
            drawRibbonSegment3D(consumer, mat, prev, cur, width, r, g, b, alpha);
            prev = cur;
        }
    }

    private static void drawRibbonSegment3D(VertexConsumer consumer, Matrix4f mat, Vec3 a, Vec3 b, float halfWidth,
                                            int r, int g, int bl, int alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-6) return;
        Vec3 fwd = dir.normalize();
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side1 = fwd.cross(worldUp).normalize().scale(halfWidth);
        Vec3 side2 = fwd.cross(side1).normalize().scale(halfWidth);

        // Two crossed quads so the beam is volumetric from every angle
        addQuad(consumer, mat, a.subtract(side1), a.add(side1), b.add(side1), b.subtract(side1), r, g, bl, alpha);
        addQuad(consumer, mat, a.subtract(side2), a.add(side2), b.add(side2), b.subtract(side2), r, g, bl, alpha);
    }

    private static void drawCrescentSlash3D(VertexConsumer consumer, Matrix4f mat, Vec3 center,
                                            Vec3 planeU, Vec3 planeV, float radius, float thickness,
                                            int r, int g, int b, int alpha) {
        int steps = 16;
        for (int i = 0; i < steps; i++) {
            float t0 = (float) i / steps;
            float t1 = (float) (i + 1) / steps;
            float ang0 = -1.25f + t0 * 2.5f;
            float ang1 = -1.25f + t1 * 2.5f;

            float w0 = thickness * Mth.sin(t0 * (float) Math.PI);
            float w1 = thickness * Mth.sin(t1 * (float) Math.PI);

            Vec3 p0Inner = center.add(planeU.scale(Math.cos(ang0) * (radius - w0)))
                    .add(planeV.scale(Math.sin(ang0) * (radius - w0)));
            Vec3 p0Outer = center.add(planeU.scale(Math.cos(ang0) * (radius + w0)))
                    .add(planeV.scale(Math.sin(ang0) * (radius + w0)));
            Vec3 p1Outer = center.add(planeU.scale(Math.cos(ang1) * (radius + w1)))
                    .add(planeV.scale(Math.sin(ang1) * (radius + w1)));
            Vec3 p1Inner = center.add(planeU.scale(Math.cos(ang1) * (radius - w1)))
                    .add(planeV.scale(Math.sin(ang1) * (radius - w1)));

            addQuad(consumer, mat, p0Inner, p0Outer, p1Outer, p1Inner, r, g, b, alpha);
            addQuad(consumer, mat, p1Inner, p1Outer, p0Outer, p0Inner, r, g, b, alpha);
        }
    }

    private static void drawConeSpike3D(VertexConsumer consumer, Matrix4f mat, Vec3 base, Vec3 tip, float baseRadius,
                                        int r, int g, int b, int alpha) {
        int sides = 6;
        for (int i = 0; i < sides; i++) {
            double a0 = 2.0 * Math.PI * i / sides;
            double a1 = 2.0 * Math.PI * (i + 1) / sides;
            Vec3 p0 = base.add(Math.cos(a0) * baseRadius, 0, Math.sin(a0) * baseRadius);
            Vec3 p1 = base.add(Math.cos(a1) * baseRadius, 0, Math.sin(a1) * baseRadius);
            addQuad(consumer, mat, p0, p1, tip, tip, r, g, b, alpha);
        }
    }

    private static void drawPillar3D(VertexConsumer consumer, Matrix4f mat, Vec3 base, float radius, float height,
                                     int sides, int r, int g, int b, int alpha) {
        for (int i = 0; i < sides; i++) {
            double a0 = 2.0 * Math.PI * i / sides;
            double a1 = 2.0 * Math.PI * (i + 1) / sides;
            Vec3 b0 = base.add(Math.cos(a0) * radius, 0, Math.sin(a0) * radius);
            Vec3 b1 = base.add(Math.cos(a1) * radius, 0, Math.sin(a1) * radius);
            Vec3 t0 = b0.add(0, height, 0);
            Vec3 t1 = b1.add(0, height, 0);
            addQuad(consumer, mat, b0, b1, t1, t0, r, g, b, alpha);
        }
    }

    private static void drawRing3D(VertexConsumer consumer, Matrix4f mat, Vec3 center, float radius, float width,
                                   int segments, int r, int g, int b, int alpha) {
        float inner = Math.max(0.05f, radius - width * 0.5f);
        float outer = radius + width * 0.5f;
        for (int i = 0; i < segments; i++) {
            double a0 = 2.0 * Math.PI * i / segments;
            double a1 = 2.0 * Math.PI * (i + 1) / segments;
            Vec3 i0 = center.add(Math.cos(a0) * inner, 0, Math.sin(a0) * inner);
            Vec3 o0 = center.add(Math.cos(a0) * outer, 0, Math.sin(a0) * outer);
            Vec3 o1 = center.add(Math.cos(a1) * outer, 0, Math.sin(a1) * outer);
            Vec3 i1 = center.add(Math.cos(a1) * inner, 0, Math.sin(a1) * inner);
            addQuad(consumer, mat, i0, o0, o1, i1, r, g, b, alpha);
            addQuad(consumer, mat, i1, o1, o0, i0, r, g, b, alpha);
        }
    }

    private static void drawOrientedRing3D(VertexConsumer consumer, Matrix4f mat, Vec3 center, Vec3 normal,
                                           float radius, float width, int segments, int r, int g, int b, int alpha) {
        Vec3 worldUp = Math.abs(normal.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = normal.cross(worldUp).normalize();
        Vec3 v = normal.cross(u).normalize();

        float inner = Math.max(0.05f, radius - width * 0.5f);
        float outer = radius + width * 0.5f;
        for (int i = 0; i < segments; i++) {
            double a0 = 2.0 * Math.PI * i / segments;
            double a1 = 2.0 * Math.PI * (i + 1) / segments;
            Vec3 dir0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 dir1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            addQuad(consumer, mat,
                    center.add(dir0.scale(inner)),
                    center.add(dir0.scale(outer)),
                    center.add(dir1.scale(outer)),
                    center.add(dir1.scale(inner)),
                    r, g, b, alpha);
        }
    }

    // =========================================================================
    // 1C. ZOLTRAAK LARGE (Perfil ondulante vivo + aros viajando + chispas)
    // =========================================================================
    private static float computeZoltraakLargeRadius(double d, double totalLen, float bellR, float timeSec, boolean expanding) {
        double x = Mth.clamp(d / Math.max(totalLen, 1.0), 0.0, 1.0);
        double ratio = Math.clamp(com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_CYLINDER_RADIUS.get()
                / com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_BELL_RADIUS.get(), .54, .82);
        double rBase = bellR * SpellContours.bell(d, bellR, ratio);

        double amp1 = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_WAVE1_AMP.get();
        double speed1 = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_WAVE1_SPEED.get();
        double amp2 = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_WAVE2_AMP.get();
        double pulseAmp = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_GLOBAL_PULSE_AMP.get();
        double pulseHz = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_GLOBAL_PULSE_HZ.get();

        double k = 0.75;
        double wave1 = amp1 * Math.sin(k * d - speed1 * k * timeSec);
        double wave2 = amp2 * (Math.sin(0.37 * d + 1.9 * timeSec) * 0.6 + Math.cos(0.23 * d - 2.7 * timeSec) * 0.4);
        double globalPulse = pulseAmp * Math.sin(Math.PI * 2.0 * pulseHz * timeSec);

        double radius = rBase * (1.0 + .18 * wave1 + .32 * wave2 + .35 * globalPulse);

        // Frente redondeado mientras se expande
        if (expanding && x > 0.95) {
            double u = (x - 0.95) / 0.05;
            radius *= Math.sqrt(Math.max(0.04, 1.0 - u * u));
        }
        return (float) Math.max(0.15, radius);
    }

    private static int[] getZoltraakLargeSegments() {
        String q = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_QUALITY.get();
        if ("LOW".equalsIgnoreCase(q)) return new int[]{32, 20};
        if ("MEDIUM".equalsIgnoreCase(q)) return new int[]{48, 32};
        return new int[]{56, 36};
    }

    // Periodic in azimuth, continuous between strips, zero at both caps.
    private static double inkScale(double a, double d, double t, float seconds) {
        double flow = d - seconds * 12;
        double fold = Math.sin(3 * a + flow * .42 + Math.sin(5 * a - seconds * 3));
        double ridge = Math.max(0, Math.sin(7 * a - flow * .68 + 1.7 * fold));
        return 1 + Math.min(1, 12 * Math.min(t, 1 - t)) *
                (.038 * fold + .092 * ridge * ridge * ridge + .017 * Math.cos(11 * a + flow * 1.17));
    }

    private static void drawZoltraakLargeTrumpet(VertexConsumer consumer, Matrix4f mat,
                                                 Vec3 start, Vec3 end, Vec3 look,
                                                 float scaleMult, float alphaMult,
                                                 float timeSec, boolean expanding, boolean shield) {
        double totalLen = start.distanceTo(end);
        if (totalLen < 0.25) return;

        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        float bellR = com.frieren.magic.ModConfig.largeBell() * scaleMult;
        int[] segs = getZoltraakLargeSegments();
        int axialSegs = segs[0];
        int radialSegs = segs[1];
        int alphaByte = Mth.clamp((int) (255.0f * alphaMult), 0, 255);
        if (alphaByte <= 4) return;

        for (int s = 0; s < axialSegs; s++) {
            float t0 = (float) s / axialSegs;
            float t1 = (float) (s + 1) / axialSegs;
            double d0 = totalLen * t0;
            double d1 = totalLen * t1;

            float r0 = computeZoltraakLargeRadius(d0, totalLen, bellR, timeSec, expanding);
            float r1 = computeZoltraakLargeRadius(d1, totalLen, bellR, timeSec, expanding);
            if (shield) {
                r0 = (float)SpellContours.contact(r0, totalLen - d0, bellR);
                r1 = (float)SpellContours.contact(r1, totalLen - d1, bellR);
            }
            Vec3 c0 = start.add(look.scale(d0));
            Vec3 c1 = start.add(look.scale(d1));

            for (int i = 0; i < radialSegs; i++) {
                float u0 = (float) i / radialSegs;
                float u1 = (float) (i + 1) / radialSegs;
                double a0 = 2.0 * Math.PI * u0;
                double a1 = 2.0 * Math.PI * u1;

                Vec3 n0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
                Vec3 n1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));

                Vec3 p00 = c0.add(n0.scale(r0 * inkScale(a0, d0, t0, timeSec)));
                Vec3 p10 = c1.add(n0.scale(r1 * inkScale(a0, d1, t1, timeSec)));
                Vec3 p11 = c1.add(n1.scale(r1 * inkScale(a1, d1, t1, timeSec)));
                Vec3 p01 = c0.add(n1.scale(r0 * inkScale(a1, d0, t0, timeSec)));

                int nx0 = Mth.clamp((int) ((n0.x * 0.5 + 0.5) * 255.0), 0, 255);
                int ny0 = Mth.clamp((int) ((n0.y * 0.5 + 0.5) * 255.0), 0, 255);
                int nz0 = Mth.clamp((int) ((n0.z * 0.5 + 0.5) * 255.0), 0, 255);

                int nx1 = Mth.clamp((int) ((n1.x * 0.5 + 0.5) * 255.0), 0, 255);
                int ny1 = Mth.clamp((int) ((n1.y * 0.5 + 0.5) * 255.0), 0, 255);
                int nz1 = Mth.clamp((int) ((n1.z * 0.5 + 0.5) * 255.0), 0, 255);

                consumer.addVertex(mat, (float) p00.x, (float) p00.y, (float) p00.z).setColor(nx0, ny0, nz0, alphaByte).setUv(t0, u0);
                consumer.addVertex(mat, (float) p10.x, (float) p10.y, (float) p10.z).setColor(nx0, ny0, nz0, alphaByte).setUv(t1, u0);
                consumer.addVertex(mat, (float) p11.x, (float) p11.y, (float) p11.z).setColor(nx1, ny1, nz1, alphaByte).setUv(t1, u1);
                consumer.addVertex(mat, (float) p01.x, (float) p01.y, (float) p01.z).setColor(nx1, ny1, nz1, alphaByte).setUv(t0, u1);
            }
        }

        // Tapa en la boca (start) y tapa en la punta (end) para que el haz sea negro opaco por detrás y por delante
        float rStart = computeZoltraakLargeRadius(0.0, totalLen, bellR, timeSec, expanding);
        float rEnd = computeZoltraakLargeRadius(totalLen, totalLen, bellR, timeSec, expanding);
        if (shield) {
            rStart = (float)SpellContours.contact(rStart, totalLen, bellR);
            rEnd = (float)SpellContours.contact(rEnd, 0, bellR);
        }
        Vec3 backN = look.scale(-1.0);
        int bnx = Mth.clamp((int) ((backN.x * 0.5 + 0.5) * 255.0), 0, 255);
        int bny = Mth.clamp((int) ((backN.y * 0.5 + 0.5) * 255.0), 0, 255);
        int bnz = Mth.clamp((int) ((backN.z * 0.5 + 0.5) * 255.0), 0, 255);
        int fnx = Mth.clamp((int) ((look.x * 0.5 + 0.5) * 255.0), 0, 255);
        int fny = Mth.clamp((int) ((look.y * 0.5 + 0.5) * 255.0), 0, 255);
        int fnz = Mth.clamp((int) ((look.z * 0.5 + 0.5) * 255.0), 0, 255);

        for (int i = 0; i < radialSegs; i++) {
            float u0 = (float) i / radialSegs;
            float u1 = (float) (i + 1) / radialSegs;
            double a0 = 2.0 * Math.PI * u0;
            double a1 = 2.0 * Math.PI * u1;
            Vec3 n0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
            Vec3 n1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));

            // Tapa trasera (boca en start, UV.x = 0.0 -> tipFade = 1.0)
            Vec3 sb0 = start.add(n0.scale(rStart));
            Vec3 sb1 = start.add(n1.scale(rStart));
            consumer.addVertex(mat, (float) start.x, (float) start.y, (float) start.z).setColor(bnx, bny, bnz, alphaByte).setUv(0.0f, u0);
            consumer.addVertex(mat, (float) sb1.x, (float) sb1.y, (float) sb1.z).setColor(bnx, bny, bnz, alphaByte).setUv(0.0f, u1);
            consumer.addVertex(mat, (float) sb0.x, (float) sb0.y, (float) sb0.z).setColor(bnx, bny, bnz, alphaByte).setUv(0.0f, u0);
            consumer.addVertex(mat, (float) start.x, (float) start.y, (float) start.z).setColor(bnx, bny, bnz, alphaByte).setUv(0.0f, u1);

            // Front cap uses local XY, offset to distinguish free flight and contact.
            float origin = shield ? 6f : 3f;
            Vec3 fe0 = end.add(n0.scale(rEnd));
            Vec3 fe1 = end.add(n1.scale(rEnd));
            consumer.addVertex(mat, (float) end.x, (float) end.y, (float) end.z).setColor(fnx, fny, fnz, alphaByte).setUv(origin, 0);
            consumer.addVertex(mat, (float) fe0.x, (float) fe0.y, (float) fe0.z).setColor(fnx, fny, fnz, alphaByte).setUv(origin + (float)Math.cos(a0), (float)Math.sin(a0));
            consumer.addVertex(mat, (float) fe1.x, (float) fe1.y, (float) fe1.z).setColor(fnx, fny, fnz, alphaByte).setUv(origin + (float)Math.cos(a1), (float)Math.sin(a1));
            consumer.addVertex(mat, (float) end.x, (float) end.y, (float) end.z).setColor(fnx, fny, fnz, alphaByte).setUv(origin, 0);
        }
    }

    private static com.frieren.magic.spell.ZoltraakSpell.BeamPath beamPath(
            net.minecraft.world.entity.LivingEntity caster, Vec3 look, double range, float tick, boolean large) {
        Vec3 eye = caster.getEyePosition(tick);
        Vec3 muzzle = large ? eye.add(look.scale(2.5)) : getSingleCircleCenter(caster, tick);
        return com.frieren.magic.spell.ZoltraakSpell.beamPath(caster, eye, muzzle, look, range, tick, large);
    }

    private static double ageTicks(net.minecraft.world.entity.LivingEntity caster, float partial) {
        return (caster instanceof Player ? TIMELINE.age(caster.getUUID()) : caster.tickCount) + partial;
    }

    private static Vec3 advancing(Vec3 start, Vec3 end, double ticks, double speed) {
        double distance = start.distanceTo(end);
        return distance < .001 ? start : start.lerp(end, BeamTiming.front(distance, ticks, speed) / distance);
    }

    private static Vec3 clipBlockAndMob(net.minecraft.world.level.Level level, Vec3 start, Vec3 look, double range, net.minecraft.world.entity.LivingEntity owner) {
        Vec3 reach = start.add(look.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(start, reach, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        Vec3 end = (hit.getType() != HitResult.Type.MISS) ? hit.getLocation() : reach;
        double bestDist = start.distanceTo(end);

        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(start, end).inflate(0.5);
        for (net.minecraft.world.entity.LivingEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                ent -> ent != owner && ent.isAlive())) {
            var opt = e.getBoundingBox().inflate(0.2).clip(start, end);
            if (opt.isPresent()) {
                double d = start.distanceTo(opt.get());
                if (d < bestDist) {
                    bestDist = d;
                    end = opt.get();
                }
            }
        }
        var shield = BarrierPlane.first(level, owner, start, end, 1);
        return shield == null ? end : shield.point();
    }

    private static void drawFlatTrumpet3DOutward(VertexConsumer consumer, Matrix4f mat,
                                                 Vec3 start, Vec3 end, Vec3 look,
                                                 float bellR, float cylR,
                                                 int r, int g, int b, int alpha) {
        double totalLen = start.distanceTo(end);
        if (totalLen < 0.15) return;

        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        int axialSegs = 16;
        int radialSegs = 20;
        for (int s = 0; s < axialSegs; s++) {
            float t0 = (float) Math.pow((double) s / axialSegs, 1.5);
            float t1 = (float) Math.pow((double) (s + 1) / axialSegs, 1.5);
            double d0 = totalLen * t0;
            double d1 = totalLen * t1;

            float r0 = cylR + (bellR - cylR) * (float) Math.exp(-d0 * 0.45);
            float r1 = cylR + (bellR - cylR) * (float) Math.exp(-d1 * 0.45);
            Vec3 c0 = start.add(look.scale(d0));
            Vec3 c1 = start.add(look.scale(d1));

            for (int i = 0; i < radialSegs; i++) {
                double a0 = 2.0 * Math.PI * i / radialSegs;
                double a1 = 2.0 * Math.PI * (i + 1) / radialSegs;
                Vec3 n0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
                Vec3 n1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));
                // Orden CCW hacia fuera (p00, p01, p11, p10) para backface culling correcto
                addQuad(consumer, mat,
                        c0.add(n0.scale(r0)), c0.add(n1.scale(r0)),
                        c1.add(n1.scale(r1)), c1.add(n0.scale(r1)),
                        r, g, b, alpha);
            }
        }
    }

    private static void drawFlatCone3DOutward(VertexConsumer consumer, Matrix4f mat,
                                              Vec3 start, Vec3 end, Vec3 look,
                                              float startR, float endR,
                                              int r, int g, int b, int alpha) {
        double totalLen = start.distanceTo(end);
        if (totalLen < 0.15) return;

        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        int axialSegs = 12;
        int radialSegs = 20;
        for (int s = 0; s < axialSegs; s++) {
            float t0 = (float) s / axialSegs;
            float t1 = (float) (s + 1) / axialSegs;
            float r0 = Mth.lerp(t0, startR, endR);
            float r1 = Mth.lerp(t1, startR, endR);
            Vec3 c0 = start.lerp(end, t0);
            Vec3 c1 = start.lerp(end, t1);

            for (int i = 0; i < radialSegs; i++) {
                double a0 = 2.0 * Math.PI * i / radialSegs;
                double a1 = 2.0 * Math.PI * (i + 1) / radialSegs;
                Vec3 n0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
                Vec3 n1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));
                // Orden CCW hacia fuera
                addQuad(consumer, mat,
                        c0.add(n0.scale(r0)), c0.add(n1.scale(r0)),
                        c1.add(n1.scale(r1)), c1.add(n0.scale(r1)),
                        r, g, b, alpha);
            }
        }
    }

    private static void drawColoredTrumpet3D(VertexConsumer consumer, Matrix4f mat,
                                             Vec3 start, Vec3 end, Vec3 look,
                                             float bellR, float cylR,
                                             int r, int g, int b, int alpha) {
        double totalLen = start.distanceTo(end);
        if (totalLen < 0.2) return;

        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        int axialSegs = 14;
        int radialSegs = 16;
        for (int s = 0; s < axialSegs; s++) {
            float t0 = (float) Math.pow((double) s / axialSegs, 1.5);
            float t1 = (float) Math.pow((double) (s + 1) / axialSegs, 1.5);
            double d0 = totalLen * t0;
            double d1 = totalLen * t1;

            float r0 = cylR + (bellR - cylR) * (float) Math.exp(-d0 * 0.55);
            float r1 = cylR + (bellR - cylR) * (float) Math.exp(-d1 * 0.55);
            Vec3 c0 = start.add(look.scale(d0));
            Vec3 c1 = start.add(look.scale(d1));

            for (int i = 0; i < radialSegs; i++) {
                double a0 = 2.0 * Math.PI * i / radialSegs;
                double a1 = 2.0 * Math.PI * (i + 1) / radialSegs;
                Vec3 n0 = right.scale(Math.cos(a0)).add(up.scale(Math.sin(a0)));
                Vec3 n1 = right.scale(Math.cos(a1)).add(up.scale(Math.sin(a1)));
                addQuad(consumer, mat,
                        c0.add(n0.scale(r0)), c1.add(n0.scale(r1)),
                        c1.add(n1.scale(r1)), c0.add(n1.scale(r0)),
                        r, g, b, alpha);
            }
        }
    }

    private static void drawShockwaveRings3D(VertexConsumer consumer, Matrix4f mat,
                                             Vec3 start, Vec3 end, Vec3 look,
                                             float bellR, float cylR,
                                             float age, float fade,
                                             int rr, int gg, int bb, int ringCount) {
        double totalLen = start.distanceTo(end);
        if (totalLen < 0.8) return;

        for (int r = 0; r < ringCount; r++) {
            float phase = ((age * 0.075f) + (float) r / ringCount) % 1.0f;
            double d = totalLen * phase;
            Vec3 ringPos = start.add(look.scale(d));
            float baseBeamR = cylR + (bellR - cylR) * (float) Math.exp(-d * 0.45);
            float ringR = baseBeamR * (1.12f + phase * 0.45f);
            float edgeFade = Mth.sin(phase * (float) Math.PI);
            int alpha = Mth.clamp((int) (220 * edgeFade * fade), 0, 255);
            if (alpha <= 6) continue;

            drawOrientedRing3D(consumer, mat, ringPos, look, ringR, Math.max(0.04f, cylR * 0.14f), 20, rr, gg, bb, alpha);
        }
    }

    private static void renderZoltraakLargeExtrasPass(VertexConsumer consumer, Minecraft mc,
                                                      PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null) return;
        float chargeSec = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_CHARGE_SEC.get().floatValue();
        float expandSpeed = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_EXPAND_SPEED.get().floatValue();
        double range = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RANGE.get();

        for (CasterEntry entry : collectActiveCasters(mc.level)) {
            if (!"zoltraak_large".equals(entry.spellId())) continue;
            var caster = entry.entity();

            Vec3 eyePos = caster.getEyePosition(partialTick);
            Vec3 look = caster.getViewVector(partialTick).normalize();
            Vec3 start = eyePos.add(look.scale(2.5));
            Vec3 reach = eyePos.add(look.scale(range));
            var path = beamPath(caster, look, range, partialTick, true);
            Vec3 end = path.end();
            boolean hasImpact = end.distanceToSqr(reach) > 0.05;
            double fullLen = start.distanceTo(end);

            float elapsedSec = (caster instanceof Player)
                    ? (TIMELINE.age(caster.getUUID()) + partialTick) / 20.0f
                    : (caster.tickCount + partialTick) / 20.0f;
            if (caster instanceof Player && elapsedSec < chargeSec) continue;

            float beamSec = (caster instanceof Player) ? (elapsedSec - chargeSec) : elapsedSec;
            double curLen = com.frieren.magic.spell.BeamTiming.length(fullLen, elapsedSec,
                    caster instanceof Player ? chargeSec : 0, expandSpeed);
            if (end.subtract(start).dot(look) <= 0) continue;
            Vec3 curEnd = start.add(look.scale(curLen));

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            drawZoltraakLargeShockwaveRings(consumer, mat, start, curEnd, look, beamSec, 1, false, path.shield());
            drawZoltraakLargeBaseAndImpactSparks(consumer, mat, start, curEnd, look,
                    path.shield() == null && hasImpact && curLen >= fullLen - 0.5, beamSec, 1.0f, caster.getId());
            poseStack.popPose();
        }
    }

    private static void renderZoltraakLargeRunicRingsPass(VertexConsumer consumer, Minecraft mc,
                                                          PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null) return;
        float chargeSec = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_CHARGE_SEC.get().floatValue();
        float expandSpeed = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_EXPAND_SPEED.get().floatValue();
        double range = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RANGE.get();

        for (CasterEntry entry : collectActiveCasters(mc.level)) {
            if (!"zoltraak_large".equals(entry.spellId())) continue;
            var caster = entry.entity();

            Vec3 eyePos = caster.getEyePosition(partialTick);
            Vec3 look = caster.getViewVector(partialTick).normalize();
            Vec3 start = eyePos.add(look.scale(2.5));
            var path = beamPath(caster, look, range, partialTick, true);
            Vec3 end = path.end();
            double fullLen = start.distanceTo(end);

            float elapsedSec = (caster instanceof Player)
                    ? (TIMELINE.age(caster.getUUID()) + partialTick) / 20.0f
                    : (caster.tickCount + partialTick) / 20.0f;
            if (caster instanceof Player && elapsedSec < chargeSec) continue;

            float beamSec = (caster instanceof Player) ? (elapsedSec - chargeSec) : elapsedSec;
            double curLen = com.frieren.magic.spell.BeamTiming.length(fullLen, elapsedSec,
                    caster instanceof Player ? chargeSec : 0, expandSpeed);
            if (end.subtract(start).dot(look) <= 0) continue;
            Vec3 curEnd = start.add(look.scale(curLen));

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            drawZoltraakLargeShockwaveRings(consumer, mat, start, curEnd, look, beamSec, 1.0f, true, path.shield());
            poseStack.popPose();
        }
    }

    private static void drawZoltraakLargeShockwaveRings(VertexConsumer consumer, Matrix4f mat,
                                                        Vec3 start, Vec3 end, Vec3 look,
                                                        float timeSec, float fade, boolean texturedRunes,
                                                        com.frieren.magic.spell.BarrierPlane.Contact contact) {
        double totalLen = start.distanceTo(end);
        if (totalLen < 1.0) return;

        float[] rgb = com.frieren.magic.ModConfig.parseHexRgb(
                com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RING_COLOR.get(), 1.0f, 1.0f, 1.0f);
        int rr = Mth.clamp((int) (rgb[0] * 255), 0, 255);
        int gg = Mth.clamp((int) (rgb[1] * 255), 0, 255);
        int bb = Mth.clamp((int) (rgb[2] * 255), 0, 255);

        float bellR = com.frieren.magic.ModConfig.largeBell();
        int ringCount = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RING_COUNT.get();
        float interval = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RING_INTERVAL_SEC.get().floatValue();
        float ringSpeed = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RING_SPEED.get().floatValue();
        float cycleDur = Math.max(0.4f, ringCount * interval);
        int ringSegs = getZoltraakLargeSegments()[1];

        for (int r = 0; r < ringCount; r++) {
            float localTime = (timeSec + r * interval) % cycleDur;
            double d = localTime * ringSpeed;
            if (d > totalLen) continue;
            float frac = (float) (d / totalLen);
            Vec3 ringPos = start.add(look.scale(d));
            float ringR = computeZoltraakLargeRadius(d, totalLen, bellR, timeSec, false) * 1.20f;
            if (contact != null && totalLen >= start.distanceTo(contact.axisPoint()) - .05)
                ringR = (float)SpellContours.contact(ringR, totalLen - d, bellR);
            if (contact != null) {
                double cosine = look.dot(contact.normal());
                double extent = (ringR * 1.08) * Math.sqrt(Math.max(0, 1 - cosine * cosine)) + .15;
                if (ringPos.subtract(contact.point()).dot(contact.normal()) < extent) continue;
            }
            float endFade = (1.0f - Mth.clamp((frac - 0.72f) / 0.28f, 0.0f, 1.0f)) * Mth.clamp(frac / 0.04f, 0.0f, 1.0f);
            int alpha = Mth.clamp((int) (245 * endFade * fade), 0, 255);
            if (alpha <= 6) continue;

            if (texturedRunes) {
                lastActiveLargeRings++;
                float rot = timeSec * 1.2f + r * 0.9f;
                drawTexturedRunicRing3D(consumer, mat, ringPos, look, ringR, ringR * .024f, ringSegs, rot, rr, gg, bb, alpha);
            } else {
                drawOrientedRing3D(consumer, mat, ringPos, look, ringR, ringR * (.064f + .042f * (r % 2)), ringSegs, rr, gg, bb, alpha);
            }
        }
    }

    private static void drawTexturedRunicRing3D(VertexConsumer consumer, Matrix4f mat, Vec3 center, Vec3 normal,
                                                float radius, float radialWidth, int segments, float uvRot,
                                                int r, int g, int b, int alpha) {
        Vec3 worldUp = Math.abs(normal.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = normal.cross(worldUp).normalize();
        Vec3 v = normal.cross(u).normalize();

        float inner = Math.max(0.05f, radius);
        float outer = radius + radialWidth;
        float axialHalf = 0.14f;
        // Banda exterior de runas en zoltraak_circle.png (r = 0.415..0.485)
        float uvInner = 0.415f;
        float uvOuter = 0.485f;
        int light = LightTexture.FULL_BRIGHT;

        for (int i = 0; i < segments; i++) {
            double a0 = 2.0 * Math.PI * i / segments;
            double a1 = 2.0 * Math.PI * (i + 1) / segments;
            Vec3 dir0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 dir1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));

            float u0i = 0.5f + uvInner * (float) Math.cos(a0 + uvRot);
            float v0i = 0.5f + uvInner * (float) Math.sin(a0 + uvRot);
            float u0o = 0.5f + uvOuter * (float) Math.cos(a0 + uvRot);
            float v0o = 0.5f + uvOuter * (float) Math.sin(a0 + uvRot);
            float u1i = 0.5f + uvInner * (float) Math.cos(a1 + uvRot);
            float v1i = 0.5f + uvInner * (float) Math.sin(a1 + uvRot);
            float u1o = 0.5f + uvOuter * (float) Math.cos(a1 + uvRot);
            float v1o = 0.5f + uvOuter * (float) Math.sin(a1 + uvRot);

            // Collar radial fino doble cara (visible de frente/diagonal)
            Vec3 ri0 = center.add(dir0.scale(inner));
            Vec3 ro0 = center.add(dir0.scale(outer));
            Vec3 ro1 = center.add(dir1.scale(outer));
            Vec3 ri1 = center.add(dir1.scale(inner));
            addTexturedQuad(consumer, mat, ri0, ro0, ro1, ri1, u0i, v0i, u0o, v0o, u1o, v1o, u1i, v1i, r, g, b, alpha, light);
            addTexturedQuad(consumer, mat, ri1, ro1, ro0, ri0, u1i, v1i, u1o, v1o, u0o, v0o, u0i, v0i, r, g, b, alpha, light);

            // Banda cilíndrica fina abrazando el haz doble cara (visible de lado con las runas)
            Vec3 f0 = center.add(dir0.scale(outer)).subtract(normal.scale(axialHalf));
            Vec3 b0 = center.add(dir0.scale(outer)).add(normal.scale(axialHalf));
            Vec3 b1 = center.add(dir1.scale(outer)).add(normal.scale(axialHalf));
            Vec3 f1 = center.add(dir1.scale(outer)).subtract(normal.scale(axialHalf));
            addTexturedQuad(consumer, mat, f0, b0, b1, f1, u0i, v0i, u0o, v0o, u1o, v1o, u1i, v1i, r, g, b, alpha, light);
            addTexturedQuad(consumer, mat, f1, b1, b0, f0, u1i, v1i, u1o, v1o, u0o, v0o, u0i, v0i, r, g, b, alpha, light);
        }
    }

    private static void addTexturedQuad(VertexConsumer consumer, Matrix4f mat,
                                        Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                                        float u0, float v0, float u1, float v1,
                                        float u2, float v2, float u3, float v3,
                                        int r, int g, int b, int alpha, int light) {
        consumer.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, alpha).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, alpha).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, alpha).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, alpha).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    private static void drawInkIntake(VertexConsumer out, Matrix4f mat, Vec3 seal, Vec3 look,
                                      float age, float charge, Vec3 camera) {
        Vec3 right = look.cross(Math.abs(look.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 up = right.cross(look);
        double radius = com.frieren.magic.ModConfig.largeBell() * (.72 + .28 * charge);
        for (int i = 0; i < 10; i++) {
            double a = i * 2.39996 + .09 * Math.sin(age * 2 + i);
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 tangent = look.cross(radial);
            double distance = radius * (.62 + .18 * Math.sin(2.4 * age + i));
            Vec3 anchor = seal.add(radial.scale(radius * (.71 + .26 * Math.cos(i * 3.6))));
            Vec3 lastA = anchor, lastB = anchor;
            for (int j = 0; j <= 18; j++) {
                double u = j / 18.0;
                double wave = 11 * u + age * 8 + i;
                Vec3 pos = anchor.subtract(look.scale(.12 + u * distance))
                        .add(radial.scale(radius * u * (.13 * Math.sin(wave) + .035 * Math.sin(wave * 2.7))))
                        .add(tangent.scale(.36 * u * Math.cos(wave * .46)));
                double width = radius * (.023 + .018 * Math.sin(wave * 1.65)) * (1 - u);
                Vec3 side = look.cross(camera.subtract(pos));
                side = (side.lengthSqr() < 1e-5 ? tangent : side.normalize()).scale(width);
                Vec3 l = pos.subtract(side), r = pos.add(side);
                if (j > 0) {
                    int alpha = (int)(240 * charge * (1 - u*u));
                    addQuad(out,mat,lastA,l,r,lastB,9,5,29,alpha);
                    if (i % 3 == 0) addQuad(out,mat,lastA,l,l.subtract(side.scale(.55)),
                            lastA.subtract(side.scale(.55)),172,181,255,alpha);
                }
                lastA = l;
                lastB = r;
            }
        }
    }

    private static void drawShieldSpill(VertexConsumer out, Matrix4f mat, Vec3 hit, Vec3 normal, float age, Vec3 camera) {
        drawShieldSpill(out, mat, hit, normal, age, camera, 1);
    }

    private static void drawShieldSpill(VertexConsumer out, Matrix4f mat, Vec3 hit, Vec3 normal, float age, Vec3 camera, float fade) {
        Vec3 right = normal.cross(Math.abs(normal.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize();
        Vec3 up = right.cross(normal);
        float radius = Math.min(1.82f, com.frieren.magic.ModConfig.largeBell());
        int count = "LOW".equalsIgnoreCase(com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_QUALITY.get()) ? 8 : 13;
        for (int i = 0; i < count; i++) {
            double angle = i * 2.39996 + .18 * Math.sin(age * 2 + i);
            Vec3 radial = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            double wave = .5 + .5 * Math.sin(age * 6 + i * 7.3 + Math.sin(age * 3.7 + i));
            Vec3 root = hit.add(normal.scale(.48)).add(radial.scale(Math.min(1.65, radius * .55)));
            Vec3 tangent = normal.cross(radial).scale(Math.sin(i * 42.7 + age * 2));
            Vec3 bend = hit.add(normal.scale(.78)).add(radial.scale(radius * (1.18 + .45 * wave))).add(tangent);
            Vec3 tip = bend.add(normal.scale(.14 + wave * wave * 1.3)).add(radial.scale(.32 + .75 * wave)).add(tangent);
            float width = (float)(.13 + .24 * wave);
            // Ink streams fan along the incident face, then peel back towards the caster.
            // Use one shared cross section per joint so the two chalk edges never separate.
            Vec3 left = null, rightEdge = null, innerL = null, innerR = null;
            Vec3 side = normal.cross(radial);
            for (int j = 0; j <= 12; j++) {
                float u = j / 12f;
                Vec3 pos = quadBezier(root, bend, tip, u)
                        .add(tangent.scale(u * .39 * Math.sin(10 * u - 7 * age + i)));
                Vec3 dir = bend.subtract(root).lerp(tip.subtract(bend), u);
                Vec3 next = dir.cross(camera.subtract(pos));
                if (next.lengthSqr() > 1e-8) side = next.normalize().scale(next.dot(side) < 0 ? -1 : 1);
                float w = width * (1 - u * u) * (.83f + .17f * Mth.sin(18 * u - age * 10 + i));
                // Clip both edges to the incident side, also when seen edge-on.
                double gap = pos.subtract(hit).dot(normal);
                double lift = .04 + Math.abs(side.dot(normal)) * w - gap;
                if (lift > 0) pos = pos.add(normal.scale(lift));
                Vec3 l = pos.subtract(side.scale(w)), r = pos.add(side.scale(w));
                Vec3 il = pos.subtract(side.scale(.82 * w)), ir = pos.add(side.scale(.82 * w));
                if (j > 0) {
                    int alpha = (int)(250 * fade * (1 - u * u * u));
                    addQuad(out, mat, left, l, il, innerL, 192, 228, 255, alpha);
                    addQuad(out, mat, innerL, il, ir, innerR, 8, 5, 29, alpha);
                    addQuad(out, mat, innerR, ir, r, rightEdge, 129, 133, 255, alpha);
                }
                left = l;
                rightEdge = r;
                innerL = il;
                innerR = ir;
            }
            double phase = (age * 2.7 + .618 * i) % 1;
            Vec3 drift = normal.scale(.6 + wave).add(radial.scale(.84)).add(tangent.scale(.28));
            Vec3 drop = tip.add(drift.scale(phase));
            Vec3 flank = side.scale(width * .32 * (1 - phase));
            Vec3 longAxis = drift.scale(.13 * (1 - phase));
            addQuad(out, mat, drop.subtract(longAxis), drop.add(flank), drop.add(longAxis), drop.subtract(flank),
                    174, 193, 255, (int)(235 * fade * (1 - phase)));
        }
    }

    private static void drawZoltraakLargeBaseAndImpactSparks(VertexConsumer consumer, Matrix4f mat,
                                                              Vec3 start, Vec3 end, Vec3 look,
                                                              boolean hasImpact, float timeSec, float fade, long seed) {
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();
        Random rand = new Random(seed ^ 0x5A01L);

        String q = com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_QUALITY.get();
        int sparkCount = "LOW".equalsIgnoreCase(q) ? 10 : ("MEDIUM".equalsIgnoreCase(q) ? 18 : 26);

        float bellR = com.frieren.magic.ModConfig.largeBell();
        // Short blue jets peel away from the muzzle during the opening pulse.
        if (timeSec < .42f) {
            float t = timeSec / .42f;
            Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            for (int i = 0; i < sparkCount / 2; i++) {
                double a = i * 2.39996;
                Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                Vec3 root = start.add(radial.scale(bellR * 1.04));
                Vec3 bend = root.add(radial.scale(.4 + t * 1.6)).add(look.scale(.45));
                Vec3 tip = bend.add(radial.scale(.6 + t)).subtract(look.scale(t * 2));
                drawDilutedCurve(consumer, mat, root, bend, tip, .18f,
                        64, 107, 255, 227, 247, 255, (int)(235 * (1 - t)), camera);
            }
        }

        // Racimos de chispas blancas agrupadas en radio ~1.5 bloques alrededor de la boca (~0.6s de vida con drag)
        for (int i = 0; i < sparkCount; i++) {
            float ang = (float) (rand.nextDouble() * Math.PI * 2.0);
            float ageFrac = ((timeSec / 0.60f) + rand.nextFloat()) % 1.0f;
            float dragCurve = 1.0f - (1.0f - ageFrac) * (1.0f - ageFrac);
            double rad = bellR * 0.72 + rand.nextDouble() * 0.45 + dragCurve * 1.15;
            double fwd = (rand.nextDouble() - 0.15) * 0.9 + dragCurve * 0.85;
            Vec3 p = start.add(look.scale(fwd))
                    .add(right.scale(Math.cos(ang) * rad))
                    .add(up.scale(Math.sin(ang) * rad));
            float sz = (0.11f + rand.nextFloat() * 0.11f) * (1.0f - ageFrac * 0.65f);
            int sAlpha = Mth.clamp((int) (245 * (1.0f - ageFrac) * fade), 0, 255);
            if (sAlpha > 8) {
                drawStarSpark3D(consumer, mat, p, right, up, sz, 255, 255, 255, sAlpha);
                drawStarSpark3D(consumer, mat, p, look, up, sz * 0.9f, 255, 255, 255, sAlpha);
            }
        }

        // Chispas agrupadas en el punto de impacto (radio ~1.5 bloques, ~0.6s con drag)
        if (hasImpact) {
            for (int i = 0; i < sparkCount / 2; i++) {
                float ang = (float) (rand.nextDouble() * Math.PI * 2.0);
                float ageFrac = ((timeSec / 0.60f) + rand.nextFloat()) % 1.0f;
                float dragCurve = 1.0f - (1.0f - ageFrac) * (1.0f - ageFrac);
                double rad = 0.35 + dragCurve * 1.35;
                Vec3 p = end.subtract(look.scale(0.15 + dragCurve * 0.65))
                        .add(right.scale(Math.cos(ang) * rad))
                        .add(up.scale(Math.sin(ang) * rad));
                float sz = (0.12f + rand.nextFloat() * 0.12f) * (1.0f - ageFrac * 0.6f);
                int sAlpha = Mth.clamp((int) (245 * (1.0f - ageFrac) * fade), 0, 255);
                if (sAlpha > 8) {
                    drawStarSpark3D(consumer, mat, p, right, up, sz, 255, 255, 255, sAlpha);
                    drawStarSpark3D(consumer, mat, p, look, up, sz * 0.9f, 255, 255, 255, sAlpha);
                }
            }
        }
    }

    private static void drawStarSpark3D(VertexConsumer consumer, Matrix4f mat, Vec3 center,
                                        Vec3 right, Vec3 up, float size,
                                        int r, int g, int b, int alpha) {
        // Estrellita de 4 puntas en diamante afilado (sin bordes rectangulares)
        float core = size * 0.18f;
        Vec3 rTip = center.add(right.scale(size));
        Vec3 lTip = center.subtract(right.scale(size));
        Vec3 uTip = center.add(up.scale(size));
        Vec3 dTip = center.subtract(up.scale(size));
        addQuad(consumer, mat, lTip, center.subtract(up.scale(core)), rTip, center.add(up.scale(core)), r, g, b, alpha);
        addQuad(consumer, mat, dTip, center.add(right.scale(core)), uTip, center.subtract(right.scale(core)), r, g, b, alpha);
    }

    private static void drawCrossSpark3D(VertexConsumer consumer, Matrix4f mat, Vec3 center,
                                         Vec3 right, Vec3 up, float size,
                                         int r, int g, int b, int alpha) {
        Vec3 h0 = center.subtract(right.scale(size));
        Vec3 h1 = center.add(right.scale(size));
        Vec3 v0 = center.subtract(up.scale(size));
        Vec3 v1 = center.add(up.scale(size));
        float thick = size * 0.22f;
        addQuad(consumer, mat,
                h0.subtract(up.scale(thick)), h1.subtract(up.scale(thick)),
                h1.add(up.scale(thick)), h0.add(up.scale(thick)), r, g, b, alpha);
        addQuad(consumer, mat,
                v0.subtract(right.scale(thick)), v1.subtract(right.scale(thick)),
                v1.add(right.scale(thick)), v0.add(right.scale(thick)), r, g, b, alpha);
    }

    private static void renderZoltraakLargeVfx(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                               float progress, float fade, boolean additive) {
        if (!additive) return;
        Vec3 look = vfx.end.subtract(vfx.start);
        if (look.lengthSqr() < 1e-6) return;
        look = look.normalize();
        float age = vfx.ageTicks / 20f;
        float expandT = Mth.clamp(progress * vfx.durationTicks / BeamTiming.BURST_TICKS, 0.0f, 1.0f);
        float easeOut = 1.0f - (1.0f - expandT) * (1.0f - expandT);
        float partial = Mth.clamp(progress * vfx.durationTicks - vfx.ageTicks, 0, 1);
        var shield = vfx.largeContact(look, partial);
        Vec3 curEnd = vfx.start.lerp(shield == null ? vfx.end : shield.axisPoint(), easeOut);
        drawZoltraakLargeShockwaveRings(consumer, mat, vfx.start, curEnd, look, age, fade, false, shield);
    }

    private static void renderZoltraakLargeImpactSparks(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                                        float progress, float fade, boolean additive) {
        if (!additive) return;
        Random rand = new Random(vfx.seed);
        int alpha = Mth.clamp((int) (245 * fade), 0, 255);
        if (alpha <= 6) return;
        Vec3 right = new Vec3(1, 0, 0);
        Vec3 up = new Vec3(0, 1, 0);
        for (int i = 0; i < 10; i++) {
            double yaw = rand.nextDouble() * Math.PI * 2.0;
            double pitch = (rand.nextDouble() - 0.3) * Math.PI * 0.7;
            double spd = (1.5 + rand.nextDouble() * 3.0) * progress;
            Vec3 p = vfx.start.add(Math.cos(yaw) * Math.cos(pitch) * spd, Math.sin(pitch) * spd, Math.sin(yaw) * Math.cos(pitch) * spd);
            drawCrossSpark3D(consumer, mat, p, right, up, 0.22f * fade, 255, 255, 255, alpha);
        }
    }

    public static Vec3 getSingleCircleCenter(net.minecraft.world.entity.LivingEntity caster, float partialTick) {
        Vec3 eyePos = caster.getEyePosition(partialTick);
        Vec3 look = caster.getViewVector(partialTick).normalize();
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();
        double handSign = (caster.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
        return eyePos.add(look.scale(1.45)).add(right.scale(handSign * 0.28)).add(up.scale(-0.14));
    }

    public static Vec3 getStaffTipPosition(net.minecraft.world.entity.LivingEntity caster, float partialTick) {
        Vec3 eyePos = caster.getEyePosition(partialTick);
        Vec3 look = caster.getViewVector(partialTick).normalize();
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();
        double handSign = (caster.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
        return eyePos.add(look.scale(1.15)).add(right.scale(handSign * 0.36)).add(up.scale(-0.18));
    }

    private static void drawDebugOriginAxes(VertexConsumer consumer, Matrix4f mat, Vec3 origin, Vec3 camPos) {
        float len = 0.75f;
        float w = 0.025f;
        drawBillboardBeamSegment(consumer, mat, origin, origin.add(len, 0, 0), camPos, w, w, 0f, 1f, 255, 60, 60, 255);
        drawBillboardBeamSegment(consumer, mat, origin, origin.add(0, len, 0), camPos, w, w, 0f, 1f, 60, 255, 60, 255);
        drawBillboardBeamSegment(consumer, mat, origin, origin.add(0, 0, len), camPos, w, w, 0f, 1f, 60, 140, 255, 255);
    }

    private static void renderCleansingSpiral(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                               float progress, float fade, boolean additive) {
        if (!additive) return;
        int alpha = (int) (200 * Math.min(progress * 6, fade * 3));
        if (alpha < 4) return;
        for (int strand = 0; strand < 2; strand++) {
            Vec3 previous = null;
            for (int i = 0; i <= 16; i++) {
                double t = progress - 0.012 * (16 - i);
                if (t < 0) continue;
                double angle = Math.PI * (strand + 3 * t);
                double radius = vfx.radius * (0.8 + 0.2 * Math.sin(Math.PI * t));
                Vec3 point = vfx.start.add(Math.cos(angle) * radius, 0.1 + 1.9 * t, Math.sin(angle) * radius);
                if (previous != null) drawRibbonSegment3D(consumer, mat, previous, point, 0.025f,
                        strand == 0 ? 255 : 142, strand == 0 ? 177 : 230, 255, alpha * i / 16);
                previous = point;
            }
        }
    }

    private static void renderZoltraakImpact(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                                float progress, float fade, boolean additive) {
        if (!additive) return;
        int alpha = Mth.clamp((int) (245 * fade), 0, 255);
        if (alpha <= 6) return;

        boolean rapid = "zoltraak_rapid_impact".equals(vfx.spellId);
        Vec3 normal = vfx.end.subtract(vfx.start);
        if (normal.lengthSqr() < 1e-6) normal = new Vec3(0, 1, 0);
        else normal = normal.normalize();
        Vec3 right = normal.cross(Math.abs(normal.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(normal);
        float radius = vfx.radius * (0.2f + 0.8f * (1 - fade * fade));
        drawCrossSpark3D(consumer, mat, vfx.start, right, up, vfx.radius * 0.6f * fade, 255, 255, 255, alpha);
        drawOrientedRing3D(consumer, mat, vfx.start, normal, radius, 0.10f * fade, 24,
                rapid ? 255 : 135, rapid ? 115 : 225, rapid ? 120 : 255, (int) (alpha * 0.75f));

        Random rand = new Random(vfx.seed);
        for (int i = 0; i < 6; i++) {
            double yaw = rand.nextDouble() * Math.PI * 2.0;
            double pitch = (rand.nextDouble() - 0.5) * Math.PI * 0.8;
            double dist = (0.4 + rand.nextDouble() * 1.4) * progress;
            Vec3 p = vfx.start.add(Math.cos(yaw) * Math.cos(pitch) * dist, Math.sin(pitch) * dist, Math.sin(yaw) * Math.cos(pitch) * dist);
            drawCrossSpark3D(consumer, mat, p, right, up, 0.14f * fade, 255, 255, 255, alpha);
        }
    }

    // =========================================================================
    // CATASTRAVIA - FASE B (Estrellas con textura RGBA, cintas continuas 14+ segs, medias lunas RGBA)
    // =========================================================================
    private static Vec3[] computeCatastraviaStarPositions(Vec3 haloCenter, Vec3 right, Vec3 up, Vec3 fwd,
                                                          byte phase, float smoothContinuousSec, float chargeFrac,
                                                          int starCount) {
        Vec3[] starPositions = new Vec3[starCount];
        for (int i = 0; i < starCount; i++) {
            // Movimiento suave continuo con partialTick (sin redondeo en posición)
            double baseAng = (Math.PI * 2.0 * i / starCount) + smoothContinuousSec * (1.25 + (i % 3) * 0.25);
            double orbitR = (phase == 0)
                    ? (1.25 + 0.25 * chargeFrac + 0.14 * Math.sin(smoothContinuousSec * 3.0 + i))
                    : (1.58 + 0.12 * Math.sin(smoothContinuousSec * 4.0 + i));
            double depthOffset = Math.sin(baseAng * 2.0 + i) * 0.28;
            starPositions[i] = haloCenter
                    .add(right.scale(Math.cos(baseAng) * orbitR))
                    .add(up.scale(Math.sin(baseAng) * orbitR * 0.88))
                    .add(fwd.scale(depthOffset));
        }
        return starPositions;
    }

    private static float computeNearCameraFade(Vec3 pos, Vec3 camPos, float startDist, float rangeDist) {
        double d = pos.distanceTo(camPos);
        return Mth.clamp((float) ((d - startDist) / rangeDist), 0.0f, 1.0f);
    }

    private static void drawTexturedBillboardQuad(VertexConsumer consumer, Matrix4f mat, Vec3 center,
                                                  Vec3 camPos, float rotRad, float halfSize,
                                                  int r, int g, int b, int alpha) {
        if (alpha <= 4) return;
        Vec3 toCam = camPos.subtract(center);
        if (toCam.lengthSqr() < 1e-5) toCam = new Vec3(0, 0, 1);
        Vec3 camDir = toCam.normalize();
        Vec3 baseRight = camDir.cross(Math.abs(camDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 baseUp = baseRight.cross(camDir).normalize();
        float c = Mth.cos(rotRad);
        float s = Mth.sin(rotRad);
        Vec3 right = baseRight.scale(c).add(baseUp.scale(s)).scale(halfSize);
        Vec3 up = baseUp.scale(c).subtract(baseRight.scale(s)).scale(halfSize);

        addQuad(consumer, mat,
                center.subtract(right).subtract(up),
                center.add(right).subtract(up),
                center.add(right).add(up),
                center.subtract(right).add(up),
                r, g, b, alpha);
    }

    private static void renderCatastraviaStarsPass(VertexConsumer consumer, Minecraft mc,
                                                   PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null || !com.frieren.magic.client.ClientAccess.hasActiveCatastravia()) return;

        double maxDistSq = Math.pow(com.frieren.magic.ModConfig.CATASTRAVIA_RENDER_DISTANCE.get(), 2.0);
        int starCount = Math.max(1, com.frieren.magic.ModConfig.CATASTRAVIA_FOCI_COUNT.get());

        for (var pkt : com.frieren.magic.client.ClientAccess.getActiveCatastravia()) {
            Vec3 origin = new Vec3(pkt.ox(), pkt.oy(), pkt.oz());
            Vec3 target = new Vec3(pkt.tx(), pkt.ty(), pkt.tz());
            var casterEntity = mc.level.getEntity(pkt.casterId());
            if (casterEntity != null) {
                origin = casterEntity.getEyePosition(partialTick);
            }
            if (origin.distanceToSqr(camPos) > maxDistSq && target.distanceToSqr(camPos) > maxDistSq) continue;

            float chargeSec = Math.max(0.5f, com.frieren.magic.ModConfig.CATASTRAVIA_CHARGE_SEC.get().floatValue());
            float smoothSec = (pkt.phaseTick() + partialTick) / 20.0f;
            float smoothContinuous = smoothSec + (pkt.phase() >= 1 ? chargeSec : 0.0f);
            // Escalonado ~12 fps ("en unos") SOLO para el parpadeo/brillo visual
            float steppedSec = (float) (Math.floor(smoothSec * 12.0f) / 12.0f);
            float steppedContinuous = steppedSec + (pkt.phase() >= 1 ? chargeSec : 0.0f);
            float chargeFrac = (pkt.phase() == 0) ? Mth.clamp(smoothSec / chargeSec, 0.0f, 1.0f) : 1.0f;

            Vec3 toTarget = target.subtract(origin);
            Vec3 fwd = toTarget.lengthSqr() > 1e-4 ? toTarget.normalize() : new Vec3(0, 0, 1);
            Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = fwd.cross(worldUp).normalize();
            Vec3 up = right.cross(fwd).normalize();
            Vec3 haloCenter = origin.add(fwd.scale(2.15));

            Vec3[] starPositions = computeCatastraviaStarPositions(
                    haloCenter, right, up, fwd, pkt.phase(), smoothContinuous, chargeFrac, starCount);

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            // Marca el punto de convergencia antes de la primera descarga.
            var shield = com.frieren.magic.spell.BarrierPlane.first(mc.level, casterEntity, origin, target, 1);
            Vec3 mark = shield == null ? target : shield.point();
            double distance = mark.distanceTo(camPos);
            if (distance > 0.8) {
                double offset = shield == null && pkt.targetEntityId() >= 0 ? 0.45 : 0.055;
                Vec3 surface = mark.lerp(camPos, offset / distance);
                float size = (float)Mth.clamp(distance * 0.024, 0.14, 0.88);
                drawProceduralStarQuad(consumer, mat, surface, camPos, size, 255, 194, 56, 235);
                double gap = size * (1.3 - chargeFrac * 0.55);
                for (Vec3 axis : new Vec3[]{right, up}) {
                    for (int sign : new int[]{-1, 1}) {
                        drawProceduralStarQuad(consumer, mat, surface.add(axis.scale(sign * gap)),
                                camPos, size * 0.28f, 255, 218, 112, 205);
                    }
                }
            }

            for (int i = 0; i < starCount; i++) {
                Vec3 pos = starPositions[i];
                float camFade = computeNearCameraFade(pos, camPos, 0.70f, 0.85f);
                if (camFade <= 0.01f) continue;

                float flashFrac = com.frieren.magic.client.ClientAccess.getFocusFlashFrac(pkt.id(), i);
                float blink = 0.62f + 0.38f * Mth.sin(steppedContinuous * 15.0f + i * 1.7f);
                float sz = ((pkt.phase() == 0) ? (0.42f + 0.22f * chargeFrac) : 0.62f)
                        * (0.80f + 0.30f * blink)
                        * (1.0f + 0.45f * flashFrac);
                // Tope de alfa por estrella para evitar saturación a masa blanca en el foco
                int alpha = Mth.clamp((int) (((150 + 55 * chargeFrac) * blink + 55 * flashFrac) * camFade), 0, 235);

                // Una sola capa procedural SDF (estrella 4 puntas dorada con núcleo blanco pequeño)
                drawProceduralStarQuad(consumer, mat, pos, camPos, sz, 255, 229, 102, alpha);
                lastCatastraviaFocusLayers++;
            }
            poseStack.popPose();
        }
    }

    private static void drawProceduralStarQuad(VertexConsumer consumer, Matrix4f mat, Vec3 center,
                                               Vec3 camPos, float halfSize, int r, int g, int b, int alpha) {
        if (alpha <= 4) return;
        Vec3 toCam = camPos.subtract(center);
        if (toCam.lengthSqr() < 1e-5) toCam = new Vec3(0, 0, 1);
        Vec3 camDir = toCam.normalize();
        Vec3 right = camDir.cross(Math.abs(camDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(halfSize);
        Vec3 up = right.normalize().cross(camDir).normalize().scale(halfSize);

        Vec3 p0 = center.subtract(right).subtract(up);
        Vec3 p1 = center.add(right).subtract(up);
        Vec3 p2 = center.add(right).add(up);
        Vec3 p3 = center.subtract(right).add(up);

        consumer.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, alpha).setUv(0.0f, 0.0f);
        consumer.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, alpha).setUv(1.0f, 0.0f);
        consumer.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, alpha).setUv(1.0f, 1.0f);
        consumer.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, alpha).setUv(0.0f, 1.0f);
    }

    private static void renderCatastraviaPhaseBPass(VertexConsumer consumer, Minecraft mc,
                                                    PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null || !com.frieren.magic.client.ClientAccess.hasActiveCatastravia()) return;

        double maxDistSq = Math.pow(com.frieren.magic.ModConfig.CATASTRAVIA_RENDER_DISTANCE.get(), 2.0);
        int starCount = Math.max(1, com.frieren.magic.ModConfig.CATASTRAVIA_FOCI_COUNT.get());
        float needleLength = com.frieren.magic.ModConfig.CATASTRAVIA_NEEDLE_LENGTH.get().floatValue();
        boolean flatDebug = com.frieren.magic.ModConfig.CATASTRAVIA_DEBUG_FLAT_NEEDLES.get();

        // 1. Chispa pequeña en la boca del foco al disparar (sin partículas decorativas extra)
        for (var pkt : com.frieren.magic.client.ClientAccess.getActiveCatastravia()) {
            if (pkt.phase() < 1) continue;
            Vec3 origin = new Vec3(pkt.ox(), pkt.oy(), pkt.oz());
            Vec3 target = new Vec3(pkt.tx(), pkt.ty(), pkt.tz());
            var casterEntity = mc.level.getEntity(pkt.casterId());
            if (casterEntity != null) origin = casterEntity.getEyePosition(partialTick);
            if (origin.distanceToSqr(camPos) > maxDistSq && target.distanceToSqr(camPos) > maxDistSq) continue;

            float chargeSec = Math.max(0.5f, com.frieren.magic.ModConfig.CATASTRAVIA_CHARGE_SEC.get().floatValue());
            float smoothContinuous = (pkt.phaseTick() + partialTick) / 20.0f + chargeSec;

            Vec3 toTarget = target.subtract(origin);
            Vec3 fwd = toTarget.lengthSqr() > 1e-4 ? toTarget.normalize() : new Vec3(0, 0, 1);
            Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = fwd.cross(worldUp).normalize();
            Vec3 up = right.cross(fwd).normalize();
            Vec3 haloCenter = origin.add(fwd.scale(2.15));

            Vec3[] starPositions = computeCatastraviaStarPositions(
                    haloCenter, right, up, fwd, pkt.phase(), smoothContinuous, 1.0f, starCount);

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            for (int i = 0; i < starCount; i++) {
                float flashFrac = com.frieren.magic.client.ClientAccess.getFocusFlashFrac(pkt.id(), i);
                if (flashFrac <= 0.01f) continue;
                Vec3 pos = starPositions[i];
                float camFade = computeNearCameraFade(pos, camPos, 0.70f, 0.85f);
                if (camFade <= 0.01f) continue;
                Vec3 toCam = camPos.subtract(pos);
                Vec3 camDir = toCam.lengthSqr() > 1e-5 ? toCam.normalize() : new Vec3(0, 0, 1);
                Vec3 sRight = camDir.cross(Math.abs(camDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                Vec3 sUp = sRight.cross(camDir).normalize();
                int sAlpha = Mth.clamp((int) (220 * flashFrac * camFade), 0, 230);
                drawStarSpark3D(consumer, mat, pos, sRight, sUp, 0.28f * (0.6f + 0.4f * flashFrac), 255, 245, 175, sAlpha);
            }
            poseStack.popPose();
        }

        // 2. Cada aguja individual simulada por el cliente: UNA sola cinta continua grande (6-10 bloques, ancho x2)
        var needles = com.frieren.magic.client.ClientAccess.getClientNeedles();
        if (!needles.isEmpty()) {
            final int segs = 12;
            final int ptsCount = segs + 1;
            Vec3[] pts = new Vec3[ptsCount];
            float[] wGold = new float[ptsCount];
            float[] wCore = new float[ptsCount];
            int[] rg = new int[ptsCount], gg = new int[ptsCount], bg = new int[ptsCount], ag = new int[ptsCount];
            int[] rw = new int[ptsCount], gw = new int[ptsCount], bw = new int[ptsCount], aw = new int[ptsCount];

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            Vec3[] crossPts = new Vec3[5];
            float[] crossWGold = new float[5];
            float[] crossWCore = new float[5];
            int[] crg = new int[5], cgg = new int[5], cbg = new int[5], cag = new int[5];
            int[] crw = new int[5], cgw = new int[5], cbw = new int[5], caw = new int[5];

            for (var n : needles) {
                if (n.pos.distanceToSqr(camPos) > maxDistSq) continue;
                float lifeFrac = Mth.clamp(1.0f - (n.age / Math.max(0.05f, n.maxAge)), 0.0f, 1.0f);
                double headT = Mth.clamp(n.curveT, 0.02, 1.0);
                double tailSpan = Math.min(headT, needleLength / Math.max(4.0, n.arcLen));
                double tailT = Math.max(0.0, headT - tailSpan);
                if (headT - tailT < 0.01) continue;

                boolean cyanAccent = ((n.seed & 3) == 0);
                for (int s = 0; s < ptsCount; s++) {
                    float u = (float) s / segs; // 0 = cola de estela, 1 = punta delantera
                    float uCurve = (float) Mth.lerp(u, tailT, headT);
                    pts[s] = quadBezier(n.origin, n.midCtrl, n.aimEnd, uCurve);

                    // Perfil de aguja afilada (anchura reducida para mayor nitidez)
                    float bodyProfile = (u < 0.78f)
                            ? (0.12f + 0.88f * (u / 0.78f))
                            : (1.0f - (u - 0.78f) / 0.22f);
                    float baseW = 0.085f * Math.max(0.05f, bodyProfile);
                    wGold[s] = baseW;
                    wCore[s] = baseW * 0.44f;

                    int a = Mth.clamp((int) ((95 + 145 * u) * Math.min(1.0f, lifeFrac * 2.2f)), 0, 240);
                    if (flatDebug) {
                        rg[s] = cyanAccent ? 0 : 255;
                        gg[s] = cyanAccent ? 220 : 210;
                        bg[s] = cyanAccent ? 255 : 40;
                        ag[s] = 230;
                    } else if (cyanAccent) {
                        rg[s] = 143; gg[s] = 216; bg[s] = 232;
                        ag[s] = (int) (a * 0.85f);
                    } else {
                        rg[s] = 255; gg[s] = (int) Mth.lerp(u, 224, 246); bg[s] = (int) Mth.lerp(u, 90, 175);
                        ag[s] = (int) (a * 0.88f);
                    }
                    rw[s] = 255; gw[s] = 255; bw[s] = 255;
                    aw[s] = a;
                }

                drawContinuousRibbon(consumer, mat, pts, wGold, rg, gg, bg, ag, camPos, true, 0.75f, 0.90f);
                if (!flatDebug) {
                    drawContinuousRibbon(consumer, mat, pts, wCore, rw, gw, bw, aw, camPos, true, 0.75f, 0.90f);
                }

                // Línea cruzada en la punta (forma de cruz del frame 49 de Catastravia)
                Vec3 tipCenter = pts[segs - 1];
                Vec3 tipTan = pts[segs].subtract(pts[Math.max(0, segs - 2)]);
                if (tipTan.lengthSqr() > 1e-6) {
                    tipTan = tipTan.normalize();
                    Vec3 toCam = camPos.subtract(tipCenter);
                    if (toCam.lengthSqr() < 1e-5) toCam = new Vec3(0, 1, 0);
                    Vec3 crossAxis = tipTan.cross(toCam);
                    if (crossAxis.lengthSqr() < 1e-6) crossAxis = new Vec3(1, 0, 0);
                    crossAxis = crossAxis.normalize();

                    float crossHalfLen = 0.30f;
                    int crossAlpha = Mth.clamp((int) (235 * Math.min(1.0f, lifeFrac * 2.2f)), 0, 240);
                    for (int k = 0; k < 5; k++) {
                        float t = (k / 4.0f) * 2.0f - 1.0f; // -1 .. +1
                        float env = 1.0f - Math.abs(t);
                        crossPts[k] = tipCenter.add(crossAxis.scale(t * crossHalfLen));
                        float cw = 0.056f * (0.12f + 0.88f * env);
                        crossWGold[k] = cw;
                        crossWCore[k] = cw * 0.46f;
                        crg[k] = flatDebug ? 255 : (cyanAccent ? 143 : 255);
                        cgg[k] = flatDebug ? 210 : (cyanAccent ? 216 : 234);
                        cbg[k] = flatDebug ? 40 : (cyanAccent ? 232 : 125);
                        cag[k] = (int) (crossAlpha * 0.88f);
                        crw[k] = 255; cgw[k] = 255; cbw[k] = 255;
                        caw[k] = crossAlpha;
                    }
                    drawContinuousRibbon(consumer, mat, crossPts, crossWGold, crg, cgg, cbg, cag, camPos, true, 0.75f, 0.90f);
                    if (!flatDebug) {
                        drawContinuousRibbon(consumer, mat, crossPts, crossWCore, crw, cgw, cbw, caw, camPos, true, 0.75f, 0.90f);
                    }
                }
                lastCatastraviaFocusLayers++;
            }
            poseStack.popPose();
        }

        // 3. Impacto de cada aguja: destello dorado pequeño + 2-4 chispas en el punto de choque
        var impacts = com.frieren.magic.client.ClientAccess.getNeedleImpacts();
        if (!impacts.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            for (var imp : impacts) {
                if (imp.pos.distanceToSqr(camPos) > maxDistSq) continue;
                float prog = Mth.clamp(imp.age / imp.maxAge, 0.0f, 1.0f);
                float fade = 1.0f - prog;
                int alpha = Mth.clamp((int) (220 * fade), 0, 230);
                if (alpha <= 6) continue;

                Vec3 toCam = camPos.subtract(imp.pos);
                Vec3 camDir = toCam.lengthSqr() > 1e-5 ? toCam.normalize() : new Vec3(0, 0, 1);
                Vec3 sRight = camDir.cross(Math.abs(camDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                Vec3 sUp = sRight.cross(camDir).normalize();

                drawStarSpark3D(consumer, mat, imp.pos, sRight, sUp, 0.36f * (0.6f + 0.5f * prog), 255, 229, 102, alpha);
                Random iRand = new Random(imp.seed);
                int sparkCount = 2 + iRand.nextInt(3); // 2-4 chispas
                for (int k = 0; k < sparkCount; k++) {
                    double yaw = iRand.nextDouble() * Math.PI * 2.0;
                    double pitch = (iRand.nextDouble() - 0.4) * Math.PI * 0.7;
                    double dist = (0.25 + iRand.nextDouble() * 0.65) * prog;
                    Vec3 sp = imp.pos.add(Math.cos(yaw) * Math.cos(pitch) * dist, Math.sin(pitch) * dist, Math.sin(yaw) * Math.cos(pitch) * dist);
                    drawStarSpark3D(consumer, mat, sp, sRight, sUp, 0.14f * fade, 255, 245, 180, alpha);
                }
            }
            poseStack.popPose();
        }
    }

    private static void renderCatastraviaCrescentsPass(VertexConsumer consumer, Minecraft mc,
                                                       PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null || !com.frieren.magic.client.ClientAccess.hasActiveCatastravia()) return;

        double maxDistSq = Math.pow(com.frieren.magic.ModConfig.CATASTRAVIA_RENDER_DISTANCE.get(), 2.0);
        String quality = com.frieren.magic.ModConfig.CATASTRAVIA_QUALITY.get();
        int crescentCount = "LOW".equalsIgnoreCase(quality) ? 2 : ("MEDIUM".equalsIgnoreCase(quality) ? 4 : 6);

        for (var pkt : com.frieren.magic.client.ClientAccess.getActiveCatastravia()) {
            if (pkt.phase() < 1) continue;
            Vec3 origin = new Vec3(pkt.ox(), pkt.oy(), pkt.oz());
            Vec3 target = new Vec3(pkt.tx(), pkt.ty(), pkt.tz());
            var casterEntity = mc.level.getEntity(pkt.casterId());
            if (casterEntity != null) {
                origin = casterEntity.getEyePosition(partialTick);
            }
            if (origin.distanceToSqr(camPos) > maxDistSq && target.distanceToSqr(camPos) > maxDistSq) continue;

            float smoothSec = (pkt.phaseTick() + partialTick) / 20.0f;
            float steppedSec = (float) (Math.floor(smoothSec * 12.0f) / 12.0f);

            Vec3 toTarget = target.subtract(origin);
            Vec3 fwd = toTarget.lengthSqr() > 1e-4 ? toTarget.normalize() : new Vec3(0, 0, 1);
            Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = fwd.cross(worldUp).normalize();
            Vec3 up = right.cross(fwd).normalize();
            Vec3 haloCenter = origin.add(fwd.scale(2.15));

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            Random cRand = new Random(pkt.id() * 5113L + 331L);
            for (int c = 0; c < crescentCount; c++) {
                float cAng = (float) (cRand.nextDouble() * Math.PI * 2.0);
                // Posición continua suave con smoothSec
                float cPhase = ((smoothSec * 1.65f) + (c % 4) * 0.02f + cRand.nextFloat() * 0.5f) % 1.0f;
                double rad = 1.45 * (1 - cPhase);
                Vec3 cPos = haloCenter.lerp(target, cPhase * 0.6)
                        .add(right.scale(Math.cos(cAng) * rad))
                        .add(up.scale(Math.sin(cAng) * rad));

                float camFade = computeNearCameraFade(cPos, camPos, 0.75f, 0.90f);
                if (camFade <= 0.01f) continue;

                float cSize = (0.13f + cRand.nextFloat() * 0.09f) * (1.0f - cPhase * 0.35f);
                int cAlpha = Mth.clamp((int) (125 * (1.0f - cPhase) * camFade), 0, 255);
                float rot = cAng + steppedSec * 2.6f;

                if (c % 5 == 0) {
                    drawTexturedBillboardQuad(consumer, mat, cPos, camPos, rot, cSize, 143, 216, 232, cAlpha);
                } else {
                    drawTexturedBillboardQuad(consumer, mat, cPos, camPos, rot, cSize, 255, 243, 160, cAlpha);
                }
            }

            poseStack.popPose();
        }
    }

    private static Vec3 quadBezier(Vec3 p0, Vec3 p1, Vec3 p2, float t) {
        float inv = 1.0f - t;
        return p0.scale(inv * inv).add(p1.scale(2.0f * inv * t)).add(p2.scale(t * t));
    }

    private static void drawCatastraviaNeedle3D(VertexConsumer consumer, Matrix4f mat, Vec3 a, Vec3 b, Vec3 camPos,
                                                float halfW0, float halfW1, int r, int g, int bl, int alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-6) return;
        Vec3 toCam = camPos.subtract(a.lerp(b, 0.5));
        if (toCam.lengthSqr() < 1e-6) toCam = new Vec3(0, 1, 0);
        Vec3 side = dir.cross(toCam);
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        side = side.normalize();
        addQuad(consumer, mat,
                a.subtract(side.scale(halfW0)), a.add(side.scale(halfW0)),
                b.add(side.scale(halfW1)), b.subtract(side.scale(halfW1)),
                r, g, bl, alpha);
    }

    // =========================================================================
    // CATASTRAVIA - FASE C (Nube gris suave sin glow + esfera hexagonal cel + fragmentos)
    // =========================================================================
    private static void renderCatastraviaSmokePass(VertexConsumer consumer, Minecraft mc,
                                                   PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null) return;
        double maxDistSq = Math.pow(com.frieren.magic.ModConfig.CATASTRAVIA_RENDER_DISTANCE.get(), 2.0);
        String quality = com.frieren.magic.ModConfig.CATASTRAVIA_QUALITY.get();
        int maxPerPlayer = com.frieren.magic.ModConfig.CATASTRAVIA_MAX_PARTICLES_PER_PLAYER.get();
        int puffCount = Math.min(maxPerPlayer / 10, "LOW".equalsIgnoreCase(quality) ? 6 : ("MEDIUM".equalsIgnoreCase(quality) ? 10 : 14));

        for (var pkt : com.frieren.magic.client.ClientAccess.getActiveCatastravia()) {
            if (pkt.phase() < 1) continue;
            Vec3 target = new Vec3(pkt.tx(), pkt.ty(), pkt.tz());
            if (target.distanceToSqr(camPos) > maxDistSq) continue;

            float smoothSec = (pkt.phaseTick() + partialTick) / 20.0f;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            Random rand = new Random(pkt.id() * 4099L + 77L);

            for (int i = 0; i < puffCount; i++) {
                float ang = (float) (rand.nextDouble() * Math.PI * 2.0);
                float phase = ((smoothSec * 0.85f) + rand.nextFloat()) % 1.0f;
                // Anillo exterior alrededor del impacto (sin tapar el núcleo brillante central)
                double rad = 1.6 + phase * 3.8;
                Vec3 pos = target.add(Math.cos(ang) * rad, (rand.nextDouble() - 0.3) * 1.6 + phase * 1.1, Math.sin(ang) * rad);
                float camFade = computeNearCameraFade(pos, camPos, 1.2f, 1.0f);
                if (camFade <= 0.01f) continue;

                float sz = (0.75f + rand.nextFloat() * 0.65f) * (0.75f + 0.45f * phase);
                int alpha = Mth.clamp((int) (88 * (1.0f - phase) * camFade), 0, 95);

                // Nube gris (#8a8776 = 138, 135, 118) con textura suave de alfa real (sin polígonos duros)
                drawTexturedBillboardQuad(consumer, mat, pos, camPos, ang, sz, 138, 135, 118, alpha);
            }
            poseStack.popPose();
        }
    }

    private static void renderCatastraviaHexBarrierPass(VertexConsumer consumer, Minecraft mc,
                                                        PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null) return;
        double maxDistSq = Math.pow(com.frieren.magic.ModConfig.CATASTRAVIA_RENDER_DISTANCE.get(), 2.0);
        String quality = com.frieren.magic.ModConfig.CATASTRAVIA_QUALITY.get();
        int rings = "LOW".equalsIgnoreCase(quality) ? 5 : 7;
        int sectors = "LOW".equalsIgnoreCase(quality) ? 10 : 14;

        for (var pkt : com.frieren.magic.client.ClientAccess.getActiveCatastravia()) {
            if (!pkt.barrierShattered() && pkt.phase() != 3) continue;
            float shatterAge = com.frieren.magic.client.ClientAccess.getCatastraviaShatterProgress(pkt.id());
            if (shatterAge < 0.0f) continue;

            Vec3 fixedPos = com.frieren.magic.client.ClientAccess.getCatastraviaShatterPos(pkt.id());
            Vec3 target = fixedPos != null ? fixedPos : new Vec3(pkt.tx(), pkt.ty(), pkt.tz());
            if (target.distanceToSqr(camPos) > maxDistSq) continue;

            float radius = 2.15f;

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            Random rand = new Random(pkt.id() * 9137L + 55L);

            for (int r = 0; r < rings; r++) {
                double lat0 = Math.PI * (-0.42 + 0.84 * r / rings);
                double lat1 = Math.PI * (-0.42 + 0.84 * (r + 1) / rings);
                for (int s = 0; s < sectors; s++) {
                    double lon0 = 2.0 * Math.PI * s / sectors;
                    double lon1 = 2.0 * Math.PI * (s + 1) / sectors;

                    Vec3 nCenter = new Vec3(
                            Math.cos((lat0 + lat1) * 0.5) * Math.cos((lon0 + lon1) * 0.5),
                            Math.sin((lat0 + lat1) * 0.5),
                            Math.cos((lat0 + lat1) * 0.5) * Math.sin((lon0 + lon1) * 0.5)
                    ).normalize();

                    // Física simple de rotura: velocidad radial + gravedad + desvanecimiento
                    float fragDelay = rand.nextFloat() * 0.25f;
                    float tFrag = Math.max(0.0f, shatterAge - fragDelay);
                    double outward = tFrag * (2.5 + rand.nextDouble() * 3.0);
                    double gravity = -4.2 * tFrag * tFrag;
                    Vec3 offset = nCenter.scale(outward).add(0.0, gravity, 0.0);
                    int alpha = Mth.clamp((int) (235 * (1.0f - tFrag * 0.95f)), 0, 255);
                    if (alpha <= 8) continue;

                    Vec3 p00 = target.add(offset).add(spherePt(lat0, lon0, radius));
                    Vec3 p10 = target.add(offset).add(spherePt(lat1, lon0, radius));
                    Vec3 p11 = target.add(offset).add(spherePt(lat1, lon1, radius));
                    Vec3 p01 = target.add(offset).add(spherePt(lat0, lon1, radius));

                    int nx = Mth.clamp((int) ((nCenter.x * 0.5 + 0.5) * 255.0), 0, 255);
                    int ny = Mth.clamp((int) ((nCenter.y * 0.5 + 0.5) * 255.0), 0, 255);
                    int nz = Mth.clamp((int) ((nCenter.z * 0.5 + 0.5) * 255.0), 0, 255);

                    consumer.addVertex(mat, (float) p00.x, (float) p00.y, (float) p00.z).setColor(nx, ny, nz, alpha).setUv(0f, 0f);
                    consumer.addVertex(mat, (float) p10.x, (float) p10.y, (float) p10.z).setColor(nx, ny, nz, alpha).setUv(0f, 1f);
                    consumer.addVertex(mat, (float) p11.x, (float) p11.y, (float) p11.z).setColor(nx, ny, nz, alpha).setUv(1f, 1f);
                    consumer.addVertex(mat, (float) p01.x, (float) p01.y, (float) p01.z).setColor(nx, ny, nz, alpha).setUv(1f, 0f);
                }
            }
            poseStack.popPose();
        }
    }

    private static Vec3 spherePt(double lat, double lon, double r) {
        return new Vec3(
                Math.cos(lat) * Math.cos(lon) * r,
                Math.sin(lat) * r,
                Math.cos(lat) * Math.sin(lon) * r
        );
    }

    private static void addQuad(VertexConsumer consumer, Matrix4f mat,
                                Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                                int r, int g, int b, int alpha) {
        int light = LightTexture.FULL_BRIGHT;
        consumer.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, alpha).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, alpha).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, alpha).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, alpha).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    private record ClientBlackHole(double x, double y, double z, float rs, float supernovaProgress) {}

    // =========================================================================
    // WALDGOSE (Tornado en el suelo) & DAOSDORG (Viento en Fuego Infernal)
    // =========================================================================
    private static void drawGroundTornadoVortex(VertexConsumer consumer, Matrix4f mat, Vec3 base,
                                                float topRadius, float height, boolean ignited,
                                                float timeSec, int alpha) {
        // Animación "en unos" (~12 fps) como el anime
        float steppedTime = (float) (Math.floor(timeSec * 12.0f) / 12.0f);
        int layers = 3;
        int vRings = 12;
        int uSegs = 20;

        for (int layer = 0; layer < layers; layer++) {
            float layerScale = 0.45f + layer * 0.28f;
            float spinSpeed = (3.8f + (layers - layer) * 1.6f) * (ignited ? 1.35f : 1.0f);
            float phaseSpin = steppedTime * spinSpeed + layer * 1.4f;

            int r, g, b, la;
            if (ignited) {
                // Fuego infernal Daosdorg (naranja dorado -> rojo intenso -> núcleo incandescente)
                if (layer == 0) { r = 255; g = 188; b = 60; la = alpha; }
                else if (layer == 1) { r = 255; g = 86; b = 18; la = (int) (alpha * 0.88f); }
                else { r = 195; g = 34; b = 12; la = (int) (alpha * 0.72f); }
            } else {
                // Polvo / viento terroso cel-shaded de Waldgose (imágenes 2 y 3)
                if (layer == 0) { r = 162; g = 151; b = 136; la = (int) (alpha * 0.92f); }
                else if (layer == 1) { r = 130; g = 119; b = 106; la = (int) (alpha * 0.85f); }
                else { r = 98; g = 89; b = 78; la = (int) (alpha * 0.78f); }
            }

            for (int vi = 0; vi < vRings; vi++) {
                float t0 = (float) vi / vRings;
                float t1 = (float) (vi + 1) / vRings;
                double y0 = base.y + t0 * height;
                double y1 = base.y + t1 * height;

                // Perfil de embudo estrecho en el suelo que se ensancha en la cima e inclina orgánicamente
                float rad0 = (0.75f + (float) Math.pow(t0, 1.35) * topRadius) * layerScale;
                float rad1 = (0.75f + (float) Math.pow(t1, 1.35) * topRadius) * layerScale;

                double bendX0 = Math.sin(t0 * 3.1 + steppedTime * 2.2) * (0.55 * t0 * topRadius * 0.45);
                double bendZ0 = Math.cos(t0 * 2.7 - steppedTime * 1.8) * (0.55 * t0 * topRadius * 0.45);
                double bendX1 = Math.sin(t1 * 3.1 + steppedTime * 2.2) * (0.55 * t1 * topRadius * 0.45);
                double bendZ1 = Math.cos(t1 * 2.7 - steppedTime * 1.8) * (0.55 * t1 * topRadius * 0.45);

                for (int ui = 0; ui < uSegs; ui++) {
                    float u0 = (float) ui / uSegs;
                    float u1 = (float) (ui + 1) / uSegs;
                    float ang0 = u0 * (float) (Math.PI * 2.0) + phaseSpin + t0 * 5.0f;
                    float ang1 = u1 * (float) (Math.PI * 2.0) + phaseSpin + t0 * 5.0f;
                    float ang0Top = u0 * (float) (Math.PI * 2.0) + phaseSpin + t1 * 5.0f;
                    float ang1Top = u1 * (float) (Math.PI * 2.0) + phaseSpin + t1 * 5.0f;

                    float wob0 = 1.0f + 0.14f * Mth.sin(ang0 * 3.0f + t0 * 6.0f);
                    float wob1 = 1.0f + 0.14f * Mth.sin(ang1 * 3.0f + t0 * 6.0f);
                    float wob0T = 1.0f + 0.14f * Mth.sin(ang0Top * 3.0f + t1 * 6.0f);
                    float wob1T = 1.0f + 0.14f * Mth.sin(ang1Top * 3.0f + t1 * 6.0f);

                    double x00 = base.x + bendX0 + Math.cos(ang0) * rad0 * wob0;
                    double z00 = base.z + bendZ0 + Math.sin(ang0) * rad0 * wob0;
                    double x10 = base.x + bendX0 + Math.cos(ang1) * rad0 * wob1;
                    double z10 = base.z + bendZ0 + Math.sin(ang1) * rad0 * wob1;
                    double x11 = base.x + bendX1 + Math.cos(ang1Top) * rad1 * wob1T;
                    double z11 = base.z + bendZ1 + Math.sin(ang1Top) * rad1 * wob1T;
                    double x01 = base.x + bendX1 + Math.cos(ang0Top) * rad1 * wob0T;
                    double z01 = base.z + bendZ1 + Math.sin(ang0Top) * rad1 * wob0T;

                    consumer.addVertex(mat, (float) x00, (float) y0, (float) z00).setColor(r, g, b, la).setUv(u0, t0);
                    consumer.addVertex(mat, (float) x10, (float) y0, (float) z10).setColor(r, g, b, la).setUv(u1, t0);
                    consumer.addVertex(mat, (float) x11, (float) y1, (float) z11).setColor(r, g, b, la).setUv(u1, t1);
                    consumer.addVertex(mat, (float) x01, (float) y1, (float) z01).setColor(r, g, b, la).setUv(u0, t1);
                }
            }
        }
    }

    // =========================================================================
    // MEDROZOBALT (Torbellino oscuro dentado + núcleos brillantes cian - Img 1)
    // =========================================================================
    private static void drawMedrozobaltJaggedVortex(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                                    float progress, float timeSec, int alpha) {
        Vec3 dir = vfx.end.subtract(vfx.start);
        Vec3 fwd = dir.lengthSqr() > 1e-4 ? dir.normalize() : new Vec3(0, 0, 1);
        Vec3 center = vfx.start.add(fwd.scale(progress * 4.5)).subtract(0, 1.5, 0);
        float steppedTime = (float) (Math.floor(timeSec * 12.0f) / 12.0f);

        int layers = 2;
        int vRings = 10;
        int uSegs = 22;
        float height = 10.5f;

        for (int layer = 0; layer < layers; layer++) {
            float spin = steppedTime * (5.5f + layer * 2.2f) + layer * 1.9f;
            int r = (layer == 0) ? 24 : 38;
            int g = (layer == 0) ? 29 : 46;
            int b = (layer == 0) ? 44 : 68;
            int la = (layer == 0) ? alpha : (int) (alpha * 0.85f);
            float scale = (layer == 0) ? 0.65f : 1.0f;

            for (int vi = 0; vi < vRings; vi++) {
                float t0 = (float) vi / vRings;
                float t1 = (float) (vi + 1) / vRings;
                double y0 = center.y + t0 * height;
                double y1 = center.y + t1 * height;
                float rad0 = (0.9f + t0 * vfx.radius * 0.72f) * scale;
                float rad1 = (0.9f + t1 * vfx.radius * 0.72f) * scale;

                for (int ui = 0; ui < uSegs; ui++) {
                    float u0 = (float) ui / uSegs;
                    float u1 = (float) (ui + 1) / uSegs;
                    float a0 = u0 * (float) (Math.PI * 2.0) + spin + t0 * 4.5f;
                    float a1 = u1 * (float) (Math.PI * 2.0) + spin + t0 * 4.5f;
                    float a0T = u0 * (float) (Math.PI * 2.0) + spin + t1 * 4.5f;
                    float a1T = u1 * (float) (Math.PI * 2.0) + spin + t1 * 4.5f;

                    // Picos irregulares afilados en la silueta como en la imagen 1
                    float jag0 = 1.0f + ((ui % 2 == 0) ? 0.36f : -0.18f) * Mth.sin(t0 * 9.0f + ui);
                    float jag1 = 1.0f + (((ui + 1) % 2 == 0) ? 0.36f : -0.18f) * Mth.sin(t0 * 9.0f + (ui + 1));
                    float jag0T = 1.0f + ((ui % 2 == 0) ? 0.36f : -0.18f) * Mth.sin(t1 * 9.0f + ui);
                    float jag1T = 1.0f + (((ui + 1) % 2 == 0) ? 0.36f : -0.18f) * Mth.sin(t1 * 9.0f + (ui + 1));

                    consumer.addVertex(mat, (float) (center.x + Math.cos(a0) * rad0 * jag0), (float) y0, (float) (center.z + Math.sin(a0) * rad0 * jag0))
                            .setColor(r, g, b, la).setUv(u0, t0);
                    consumer.addVertex(mat, (float) (center.x + Math.cos(a1) * rad0 * jag1), (float) y0, (float) (center.z + Math.sin(a1) * rad0 * jag1))
                            .setColor(r, g, b, la).setUv(u1, t0);
                    consumer.addVertex(mat, (float) (center.x + Math.cos(a1T) * rad1 * jag1T), (float) y1, (float) (center.z + Math.sin(a1T) * rad1 * jag1T))
                            .setColor(r, g, b, la).setUv(u1, t1);
                    consumer.addVertex(mat, (float) (center.x + Math.cos(a0T) * rad1 * jag0T), (float) y1, (float) (center.z + Math.sin(a0T) * rad1 * jag0T))
                            .setColor(r, g, b, la).setUv(u0, t1);
                }
            }
        }
    }

    private static void renderMedrozobaltCoresPass(VertexConsumer consumer, PoseStack poseStack,
                                                   Vec3 camPos, float partialTick) {
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!"medrozobalt".equals(vfx.spellId)) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            int alpha = Mth.clamp((int) (255 * Math.sin(Math.min(1.0f, progress * 1.15f) * Math.PI)), 12, 255);

            Vec3 dir = vfx.end.subtract(vfx.start);
            Vec3 fwd = dir.lengthSqr() > 1e-4 ? dir.normalize() : new Vec3(0, 0, 1);
            Vec3 center = vfx.start.add(fwd.scale(progress * 4.5));

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            // Dos núcleos luminosos cian brillantes dentro del torbellino oscuro (como la imagen 1)
            for (int c = 0; c < 3; c++) {
                float yOff = (c - 1) * 2.7f + Mth.sin(progress * 8.0f + c * 2.0f) * 0.45f;
                double orbitAng = progress * 10.0 + c * 2.1;
                Vec3 corePos = center.add(Math.cos(orbitAng) * 0.85, yOff, Math.sin(orbitAng) * 0.85);

                Vec3 toCam = camPos.subtract(corePos);
                if (toCam.lengthSqr() < 1e-5) toCam = new Vec3(0, 0, 1);
                Vec3 camDir = toCam.normalize();
                Vec3 right = camDir.cross(Math.abs(camDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                Vec3 up = right.cross(camDir).normalize();

                float coreSize = (c == 1 ? 1.15f : 0.78f) * (0.85f + 0.25f * Mth.sin(progress * 18.0f + c));
                drawStarSpark3D(consumer, mat, corePos, right, up, coreSize * 1.3f, 80, 232, 255, (int) (alpha * 0.85f));
                drawStarSpark3D(consumer, mat, corePos, right, up, coreSize * 0.65f, 230, 255, 255, alpha);
            }

            // Tajos cian cortantes girando alrededor
            for (int s = 0; s < 4; s++) {
                double ang = progress * 14.0 + s * (Math.PI * 0.5);
                Vec3 p0 = center.add(Math.cos(ang) * 2.6, (s - 1.5) * 1.4, Math.sin(ang) * 2.6);
                Vec3 p1 = center.add(Math.cos(ang + 1.1) * 3.4, (s - 1.0) * 1.4 + 0.9, Math.sin(ang + 1.1) * 3.4);
                drawCatastraviaNeedle3D(consumer, mat, p0, p1, camPos, 0.22f, 0.04f, 110, 240, 255, (int) (alpha * 0.88f));
                drawCatastraviaNeedle3D(consumer, mat, p0, p1, camPos, 0.09f, 0.02f, 255, 255, 255, alpha);
            }
            poseStack.popPose();
        }
    }

    // =========================================================================
    // NEPHTEAR (Lanzas/rombos planos de hielo de Lawine - Imagen 4)
    // =========================================================================
    private static void renderNephtearHaloAndSpearsPass(VertexConsumer consumer, Minecraft mc,
                                                        PoseStack poseStack, Vec3 camPos,
                                                        float partialTick, boolean additive) {
        if (mc.level == null) return;

        // 1. Halo de lanzas de hielo en rombo flotando alrededor del lanzador
        if (com.frieren.magic.client.ClientAccess.hasActiveNephtear()) {
            for (var pkt : com.frieren.magic.client.ClientAccess.getActiveNephtear()) {
                var caster = mc.level.getEntity(pkt.casterId());
                if (caster == null) continue;
                Vec3 eye = caster.getEyePosition(partialTick);
                Vec3 target = new Vec3(pkt.tx(), pkt.ty(), pkt.tz());
                Vec3 look = target.subtract(eye);
                if (look.lengthSqr() < 1e-4) look = caster.getLookAngle();
                look = look.normalize();

                poseStack.pushPose();
                poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                Matrix4f mat = poseStack.last().pose();

                int count = com.frieren.magic.spell.NephtearManager.HALO_SPEAR_COUNT;
                float t = (pkt.phaseTick() + partialTick) / 20.0f;
                for (int i = 0; i < count; i++) {
                    Vec3 spearPos = com.frieren.magic.spell.NephtearManager.computeHaloSpearPos(eye, look, i, count)
                            .add(0, Math.sin(t * 4.5 + i) * 0.08, 0);
                    Vec3 aimDir = target.subtract(spearPos);
                    if (aimDir.lengthSqr() < 1e-4) aimDir = look;
                    aimDir = aimDir.normalize();

                    float len = 1.65f + (i % 2) * 0.35f;
                    float width = 0.28f + (i % 3) * 0.05f;
                    if (!additive) {
                        drawIceDiamondSpear3D(consumer, mat, spearPos, aimDir, len, width, 150, 218, 240, 215);
                    } else {
                        drawIceDiamondSpear3D(consumer, mat, spearPos, aimDir, len * 0.85f, width * 0.55f, 225, 250, 255, 195);
                    }
                }
                poseStack.popPose();
            }
        }

        // 2. Lanzas disparadas viajando a toda velocidad
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!"nephtear_spear".equals(vfx.spellId)) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            Vec3 curPos = vfx.start.lerp(vfx.end, progress);
            Vec3 dir = vfx.end.subtract(vfx.start);
            if (dir.lengthSqr() < 1e-4) continue;
            dir = dir.normalize();

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            if (!additive) {
                drawIceDiamondSpear3D(consumer, mat, curPos, dir, 2.3f, 0.34f, 148, 220, 244, 235);
            } else {
                drawIceDiamondSpear3D(consumer, mat, curPos, dir, 2.0f, 0.18f, 235, 252, 255, 235);
                Vec3 tail = curPos.subtract(dir.scale(2.8));
                drawCatastraviaNeedle3D(consumer, mat, tail, curPos, camPos, 0.04f, 0.16f, 175, 236, 255, 165);
            }
            poseStack.popPose();
        }
    }

    private static void drawIceDiamondSpear3D(VertexConsumer consumer, Matrix4f mat,
                                              Vec3 center, Vec3 dir, float length, float halfWidth,
                                              int r, int g, int b, int alpha) {
        Vec3 fwd = dir.normalize();
        Vec3 worldUp = Math.abs(fwd.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 side = fwd.cross(worldUp).normalize();
        Vec3 flatUp = side.cross(fwd).normalize();

        // Geometría plana en rombo afilado (punta frontal larga + cola corta + leve grosor cristalino)
        Vec3 tip = center.add(fwd.scale(length * 0.65f));
        Vec3 tail = center.subtract(fwd.scale(length * 0.35f));
        Vec3 left = center.subtract(side.scale(halfWidth)).add(flatUp.scale(halfWidth * 0.18f));
        Vec3 right = center.add(side.scale(halfWidth)).subtract(flatUp.scale(halfWidth * 0.18f));

        addQuad(consumer, mat, tail, right, tip, left, r, g, b, alpha);
        addQuad(consumer, mat, tail, left, tip, right, r, g, b, alpha);
    }

    private static void renderNephtearImpact(VertexConsumer consumer, Matrix4f mat, ActiveVfx vfx,
                                             float progress, float fade, boolean additive) {
        int alpha = Mth.clamp((int) (240 * fade), 0, 255);
        if (alpha <= 6) return;
        Vec3 right = new Vec3(1, 0, 0);
        Vec3 up = new Vec3(0, 1, 0);
        drawCrossSpark3D(consumer, mat, vfx.start, right, up, 0.55f * (0.4f + progress * 0.8f),
                additive ? 235 : 155, 245, 255, alpha);
        Random rand = new Random(vfx.seed);
        for (int i = 0; i < 6; i++) {
            double yaw = rand.nextDouble() * Math.PI * 2.0;
            double pitch = (rand.nextDouble() - 0.5) * Math.PI * 0.7;
            double dist = (0.3 + rand.nextDouble() * 1.4) * progress;
            Vec3 p = vfx.start.add(Math.cos(yaw) * Math.cos(pitch) * dist, Math.sin(pitch) * dist, Math.sin(yaw) * Math.cos(pitch) * dist);
            drawIceDiamondSpear3D(consumer, mat, p, new Vec3(Math.cos(yaw), Math.sin(pitch), Math.sin(yaw)),
                    0.55f * fade, 0.12f * fade, 180, 238, 255, alpha);
        }
    }

    // =========================================================================
    // FLIGHT (Magia de Vuelo - estelas sutiles y halo de levitación bajo los pies)
    // =========================================================================
    private static void renderFlightEffectsPass(VertexConsumer consumer, Minecraft mc,
                                                PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (mc.level == null || !com.frieren.magic.client.ClientFlightHandler.hasFlyingPlayers()) return;

        float time = (mc.level.getGameTime() + partialTick) / 20.0f;
        for (Player player : mc.level.players()) {
            if (!com.frieren.magic.client.ClientFlightHandler.isFlying(player.getUUID())) continue;

            var state = com.frieren.magic.client.ClientFlightHandler.getMotionState(player.getUUID());
            float speed = state != null ? state.getSpeed(partialTick) : 0.0f;

            Vec3 pos = player.getPosition(partialTick);
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            // Sutil anillo/brizna mágica cian-blanca bajo los pies al levitar
            float ringR = 0.52f + 0.08f * Mth.sin(time * 4.5f);
            int ringAlpha = Mth.clamp((int) (95 - speed * 45.0f), 25, 110);
            drawRing3D(consumer, mat, pos.add(0, 0.08, 0), ringR, 0.07f, 16, 170, 238, 255, ringAlpha);

            // Estelas de viento cuando vuela rápido
            if (speed > 0.35f) {
                float streakAlpha = Mth.clamp((speed - 0.35f) / 0.70f, 0.0f, 1.0f);
                int sa = (int) (135 * streakAlpha);
                double yawRad = Math.toRadians(player.getYRot());
                Vec3 back = new Vec3(Math.sin(yawRad), 0, -Math.cos(yawRad));
                Vec3 side = new Vec3(-Math.cos(yawRad), 0, -Math.sin(yawRad));

                for (int s = -1; s <= 1; s += 2) {
                    Vec3 w0 = pos.add(0, 0.95, 0).add(side.scale(s * 0.48));
                    Vec3 w1 = w0.add(back.scale(1.4 + speed * 2.2));
                    drawCatastraviaNeedle3D(consumer, mat, w0, w1, camPos, 0.06f, 0.01f, 190, 244, 255, sa);
                }
            }

            poseStack.popPose();
        }
    }

    // =========================================================================
    // BARRIER HIT VFX (Reacciones únicas por hechizo con dilución por distancia)
    // =========================================================================
    private static void renderBarrierHitEffectsPass(VertexConsumer consumer, Minecraft mc,
                                                    PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (ACTIVE_EFFECTS.isEmpty()) return;

        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!vfx.spellId.startsWith("barrier_hit_")) continue;
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            float timeFade = 1.0f - progress;
            if (timeFade <= 0.02f) continue;

            Vec3 center = vfx.start;
            Vec3 outDir = vfx.end.subtract(vfx.start);
            if (outDir.lengthSqr() < 1e-4) outDir = new Vec3(0, 0, 1);
            outDir = outDir.normalize();
            Vec3 worldUp = Math.abs(outDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = outDir.cross(worldUp).normalize();
            Vec3 up = right.cross(outDir).normalize();
            float integrity = Mth.clamp(vfx.radius, 0.0f, 1.0f);

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();
            Random rand = new Random(vfx.seed);

            switch (vfx.spellId) {
                case "barrier_hit_catastravia" -> {
                    // Pequeñas partículas/fragmentos de luz amarillos de lanzas rompiéndose
                    int count = 5;
                    for (int i = 0; i < count; i++) {
                        double a = rand.nextDouble() * Math.PI * 2.0;
                        double spread = 0.4 + rand.nextDouble() * 0.9;
                        Vec3 dir = right.scale(Math.cos(a) * spread).add(up.scale(Math.sin(a) * spread))
                                .add(outDir.scale(-0.45 - rand.nextDouble() * 0.4)).normalize();
                        Vec3 p0 = center.add(dir.scale(progress * 1.4));
                        Vec3 p1 = p0.add(dir.scale(0.55f * timeFade));
                        drawDilutedRay(consumer, mat, p0, p1, 0.07f, 255, 229, 102, 255, 255, 220, (int) (235 * timeFade), camPos);
                    }
                    drawStarSpark3D(consumer, mat, center, right, up, 0.28f * timeFade, 255, 235, 130, (int) (210 * timeFade));
                }
                case "barrier_hit_zoltraak_rapid" -> {
                    // Rapid: se desvía en un rayo cian-blanco que se diluye con la distancia
                    double a = rand.nextDouble() * Math.PI * 2.0;
                    Vec3 defl = right.scale(Math.cos(a) * 0.85).add(up.scale(Math.sin(a) * 0.85))
                            .add(outDir.scale(-0.55)).normalize();
                    double len = 2.6 + progress * 3.8;
                    drawDilutedRay(consumer, mat, center, center.add(defl.scale(len)),
                            0.14f, 56, 189, 248, 255, 255, 255, (int) (235 * timeFade), camPos);
                }
                case "barrier_hit_zoltraak_single" -> {
                    // Single: se desvía hacia varios lados al mismo tiempo en líneas del color del hechizo
                    int rays = 5;
                    for (int i = 0; i < rays; i++) {
                        double a = (Math.PI * 2.0 * i / rays) + rand.nextDouble() * 0.6;
                        Vec3 defl = right.scale(Math.cos(a) * 0.95).add(up.scale(Math.sin(a) * 0.95))
                                .add(outDir.scale(-0.42 - rand.nextDouble() * 0.35)).normalize();
                        double len = 2.2 + progress * 3.6 + rand.nextDouble() * 1.2;
                        drawDilutedRay(consumer, mat, center, center.add(defl.scale(len)),
                                0.13f, 56, 189, 248, 255, 255, 255, (int) (225 * timeFade), camPos);
                    }
                }
                case "barrier_hit_zoltraak_large" -> {
                    // The spill is continuous. Avoid a new shock ring every damage tick.
                }
                case "barrier_hit_vollzanbel" -> {
                    // Fuego infernal carmesí desparramándose por los bordes y desviándose
                    for (int i = 0; i < 6; i++) {
                        double a = (Math.PI * 2.0 * i / 6.0) + rand.nextDouble() * 0.5;
                        Vec3 radDir = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                        Vec3 rim = center.add(radDir.scale(1.75));
                        Vec3 end = rim.add(radDir.scale(1.5 + progress * 2.4)).add(outDir.scale(0.8 + progress * 1.4));
                        drawDilutedCurve(consumer, mat, center, rim, end, 0.24f,
                                255, 42, 58, 255, 190, 200, (int) (225 * timeFade), camPos);
                    }
                }
                case "barrier_hit_judradjim" -> {
                    // Arcos eléctricos violeta-blanco quebrados desviándose
                    for (int i = 0; i < 4; i++) {
                        double a = (Math.PI * 2.0 * i / 4.0) + rand.nextDouble() * 0.7;
                        Vec3 defl = right.scale(Math.cos(a) * 0.9).add(up.scale(Math.sin(a) * 0.9))
                                .add(outDir.scale(-0.5)).normalize();
                        Vec3 mid = center.add(defl.scale(1.4 + progress)).add(right.scale((rand.nextDouble() - 0.5) * 0.8));
                        Vec3 end = center.add(defl.scale(3.0 + progress * 2.5));
                        drawDilutedCurve(consumer, mat, center, mid, end, 0.14f,
                                185, 115, 255, 255, 255, 255, (int) (235 * timeFade), camPos);
                    }
                }
                case "barrier_hit_nephtear" -> {
                    // Fragmentos de cristal de hielo rebotando
                    for (int i = 0; i < 5; i++) {
                        double a = rand.nextDouble() * Math.PI * 2.0;
                        Vec3 defl = right.scale(Math.cos(a) * 0.85).add(up.scale(Math.sin(a) * 0.85))
                                .add(outDir.scale(-0.55)).normalize();
                        Vec3 p = center.add(defl.scale(0.5 + progress * 2.6));
                        drawIceDiamondSpear3D(consumer, mat, p, defl, 0.65f * timeFade, 0.14f * timeFade,
                                185, 240, 255, (int) (225 * timeFade));
                    }
                }
                case "barrier_hit_reelseiden", "barrier_hit_medrozobalt" -> {
                    int rCol = "barrier_hit_reelseiden".equals(vfx.spellId) ? 140 : 100;
                    int gCol = "barrier_hit_reelseiden".equals(vfx.spellId) ? 255 : 230;
                    for (int i = 0; i < 4; i++) {
                        double a = rand.nextDouble() * Math.PI * 2.0;
                        Vec3 defl = right.scale(Math.cos(a) * 0.95).add(up.scale(Math.sin(a) * 0.95))
                                .add(outDir.scale(-0.45)).normalize();
                        drawDilutedRay(consumer, mat, center, center.add(defl.scale(2.2 + progress * 2.2)),
                                0.12f, rCol, gCol, 255, 255, 255, 255, (int) (220 * timeFade), camPos);
                    }
                }
                default -> {
                    // wind_fire: ráfagas desviándose alrededor del escudo
                    for (int i = 0; i < 4; i++) {
                        double a = (Math.PI * 2.0 * i / 4.0) + rand.nextDouble() * 0.6;
                        Vec3 radDir = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                        Vec3 rim = center.add(radDir.scale(1.65));
                        drawDilutedCurve(consumer, mat, center, rim, rim.add(radDir.scale(1.6 + progress * 1.8)),
                                0.16f, 180, 200, 210, 235, 245, 255, (int) (185 * timeFade), camPos);
                    }
                }
            }

            poseStack.popPose();
        }
    }

    private static void drawDilutedRay(VertexConsumer consumer, Matrix4f mat, Vec3 start, Vec3 end,
                                       float startW, int er, int eg, int eb, int cr, int cg, int cb,
                                       int baseAlpha, Vec3 camPos) {
        int segs = 6;
        Vec3[] pts = new Vec3[segs + 1];
        float[] wEdge = new float[segs + 1];
        float[] wCore = new float[segs + 1];
        int[] re = new int[segs + 1], ge = new int[segs + 1], be = new int[segs + 1], ae = new int[segs + 1];
        int[] rc = new int[segs + 1], gc = new int[segs + 1], bc = new int[segs + 1], ac = new int[segs + 1];
        for (int s = 0; s <= segs; s++) {
            float u = (float) s / segs;
            pts[s] = start.lerp(end, u);
            float distFade = (float) Math.pow(1.0f - u, 1.5);
            float rgbScale = distFade * (baseAlpha / 255.0f);
            wEdge[s] = startW * (1.0f - u * 0.85f);
            wCore[s] = wEdge[s] * 0.42f;
            re[s] = Mth.clamp((int) (er * rgbScale), 0, 255);
            ge[s] = Mth.clamp((int) (eg * rgbScale), 0, 255);
            be[s] = Mth.clamp((int) (eb * rgbScale), 0, 255);
            ae[s] = Mth.clamp((int) (baseAlpha * distFade), 0, 255);
            rc[s] = Mth.clamp((int) (cr * rgbScale), 0, 255);
            gc[s] = Mth.clamp((int) (cg * rgbScale), 0, 255);
            bc[s] = Mth.clamp((int) (cb * rgbScale), 0, 255);
            ac[s] = Mth.clamp((int) (baseAlpha * distFade), 0, 255);
        }
        drawContinuousRibbon(consumer, mat, pts, wEdge, re, ge, be, ae, camPos, true, 0.35f, 0.55f);
        drawContinuousRibbon(consumer, mat, pts, wCore, rc, gc, bc, ac, camPos, true, 0.35f, 0.55f);
    }

    private static void drawDilutedCurve(VertexConsumer consumer, Matrix4f mat, Vec3 p0, Vec3 p1, Vec3 p2,
                                         float startW, int er, int eg, int eb, int cr, int cg, int cb,
                                         int baseAlpha, Vec3 camPos) {
        int segs = 8;
        Vec3[] pts = new Vec3[segs + 1];
        float[] wEdge = new float[segs + 1];
        float[] wCore = new float[segs + 1];
        int[] re = new int[segs + 1], ge = new int[segs + 1], be = new int[segs + 1], ae = new int[segs + 1];
        int[] rc = new int[segs + 1], gc = new int[segs + 1], bc = new int[segs + 1], ac = new int[segs + 1];
        for (int s = 0; s <= segs; s++) {
            float u = (float) s / segs;
            pts[s] = quadBezier(p0, p1, p2, u);
            float distFade = (float) Math.pow(1.0f - u, 1.45);
            float rgbScale = distFade * (baseAlpha / 255.0f);
            wEdge[s] = startW * (1.0f - u * 0.82f);
            wCore[s] = wEdge[s] * 0.42f;
            re[s] = Mth.clamp((int) (er * rgbScale), 0, 255);
            ge[s] = Mth.clamp((int) (eg * rgbScale), 0, 255);
            be[s] = Mth.clamp((int) (eb * rgbScale), 0, 255);
            ae[s] = Mth.clamp((int) (baseAlpha * distFade), 0, 255);
            rc[s] = Mth.clamp((int) (cr * rgbScale), 0, 255);
            gc[s] = Mth.clamp((int) (cg * rgbScale), 0, 255);
            bc[s] = Mth.clamp((int) (cb * rgbScale), 0, 255);
            ac[s] = Mth.clamp((int) (baseAlpha * distFade), 0, 255);
        }
        drawContinuousRibbon(consumer, mat, pts, wEdge, re, ge, be, ae, camPos, true, 0.35f, 0.55f);
        drawContinuousRibbon(consumer, mat, pts, wCore, rc, gc, bc, ac, camPos, true, 0.35f, 0.55f);
    }

    // =========================================================================
    // AONDOR FASE D (Ehe, Daa, Edo, Ashe, Tia, Ien)
    // =========================================================================
    private static void renderAonEffectsPass(VertexConsumer consumer, Minecraft mc,
                                             PoseStack poseStack, Vec3 camPos, float partialTick) {
        float timeSec = ((mc.level != null ? mc.level.getGameTime() : 0L) + partialTick) / 20.0f;

        // 1. Efectos persistentes (Ehe columna de fuego, Edo pared de luz, Ashe luz sin calor)
        if (com.frieren.magic.client.aondor.AonClientDrafts.hasActiveEffects()) {
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            for (var eff : com.frieren.magic.client.aondor.AonClientDrafts.getActiveEffects()) {
                Vec3 origin = new Vec3(eff.x(), eff.y(), eff.z());
                float fade = 1.0f - Math.max(0.0f, (eff.lifeProgress() - 0.80f) / 0.20f);
                int alpha = Mth.clamp((int) (235 * fade), 8, 240);

                if (eff.effectType() == com.frieren.magic.network.SyncAonEffectPacket.TYPE_EHE) {
                    Vec3 dir = new Vec3(eff.dx(), eff.dy(), eff.dz()).normalize();
                    Vec3 worldUp = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                    Vec3 right = dir.cross(worldUp).normalize();
                    Vec3 up = right.cross(dir).normalize();
                    float rad = eff.sizeA();
                    float len = eff.sizeB();

                    // Columna de fuego en espiral (núcleo blanco-dorado + lenguas naranja-rojo)
                    int segs = 12;
                    for (int arm = 0; arm < 4; arm++) {
                        Vec3[] pts = new Vec3[segs + 1];
                        float[] w = new float[segs + 1];
                        int[] rr = new int[segs + 1], gg = new int[segs + 1], bb = new int[segs + 1], aa = new int[segs + 1];
                        double baseA = timeSec * 7.5 + arm * (Math.PI * 0.5);
                        for (int s = 0; s <= segs; s++) {
                            float u = (float) s / segs;
                            double a = baseA + u * 5.0;
                            float r = rad * (0.35f + 0.65f * Mth.sin(u * (float) Math.PI));
                            pts[s] = origin.add(dir.scale(u * len)).add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
                            w[s] = rad * (0.42f - u * 0.22f);
                            rr[s] = 255;
                            gg[s] = (int) Mth.lerp(u, 220, 75);
                            bb[s] = (int) Mth.lerp(u, 110, 18);
                            aa[s] = (int) (alpha * (1.0f - u * 0.65f));
                        }
                        drawContinuousRibbon(consumer, mat, pts, w, rr, gg, bb, aa, camPos, true, 0.4f, 0.6f);
                    }
                    drawDilutedRay(consumer, mat, origin, origin.add(dir.scale(len)),
                            rad * 0.45f, 255, 160, 40, 255, 250, 210, alpha, camPos);
                } else if (eff.effectType() == com.frieren.magic.network.SyncAonEffectPacket.TYPE_EDO) {
                    Vec3 uAx = new Vec3(eff.ux(), eff.uy(), eff.uz()).normalize();
                    Vec3 vAx = new Vec3(eff.vx(), eff.vy(), eff.vz()).normalize();
                    float hw = eff.sizeA();
                    float hh = eff.sizeB();
                    Vec3 c00 = origin.add(uAx.scale(-hw)).add(vAx.scale(-hh));
                    Vec3 c10 = origin.add(uAx.scale(hw)).add(vAx.scale(-hh));
                    Vec3 c11 = origin.add(uAx.scale(hw)).add(vAx.scale(hh));
                    Vec3 c01 = origin.add(uAx.scale(-hw)).add(vAx.scale(hh));
                    // Panel traslúcido dorado-blanco + marco luminoso
                    addQuad(consumer, mat, c00, c10, c11, c01, 255, 238, 160, (int) (alpha * 0.35f));
                    addQuad(consumer, mat, c01, c11, c10, c00, 255, 238, 160, (int) (alpha * 0.35f));
                    drawDilutedRay(consumer, mat, c00, c10, 0.06f, 255, 225, 110, 255, 255, 240, alpha, camPos);
                    drawDilutedRay(consumer, mat, c10, c11, 0.06f, 255, 225, 110, 255, 255, 240, alpha, camPos);
                    drawDilutedRay(consumer, mat, c11, c01, 0.06f, 255, 225, 110, 255, 255, 240, alpha, camPos);
                    drawDilutedRay(consumer, mat, c01, c00, 0.06f, 255, 225, 110, 255, 255, 240, alpha, camPos);
                } else if (eff.effectType() == com.frieren.magic.network.SyncAonEffectPacket.TYPE_ASHE) {
                    // Orbe de luz fría blanca-dorada sin calor
                    Vec3 toCam = camPos.subtract(origin);
                    Vec3 camDir = toCam.lengthSqr() > 1e-5 ? toCam.normalize() : new Vec3(0, 0, 1);
                    Vec3 rAx = camDir.cross(Math.abs(camDir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
                    Vec3 uAx = rAx.cross(camDir).normalize();
                    float pulse = 0.85f + 0.15f * Mth.sin(timeSec * 3.5f);
                    float sz = Math.max(0.28f, eff.sizeA()) * pulse;
                    drawStarSpark3D(consumer, mat, origin, rAx, uAx, sz * 1.45f, 255, 235, 145, (int) (alpha * 0.78f));
                    drawStarSpark3D(consumer, mat, origin, rAx, uAx, sz * 0.75f, 255, 255, 245, alpha);
                }
            }
            poseStack.popPose();
        }

        // 2. Efectos instantáneos (Daa ráfaga explosiva, Tia estela, Ien curación)
        for (ActiveVfx vfx : ACTIVE_EFFECTS) {
            if (!vfx.spellId.startsWith("aon_")) continue;
            float prog = Mth.clamp((vfx.ageTicks + partialTick) / vfx.durationTicks, 0.0f, 1.0f);
            float fade = 1.0f - prog;
            int alpha = Mth.clamp((int) (240 * fade), 6, 245);

            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            if ("aon_daa_burst".equals(vfx.spellId)) {
                drawDilutedRay(consumer, mat, vfx.start, vfx.end, 0.28f * fade, 255, 220, 110, 255, 255, 245, alpha, camPos);
                Random r = new Random(vfx.seed);
                for (int i = 0; i < 8; i++) {
                    double yaw = r.nextDouble() * Math.PI * 2.0;
                    double pitch = (r.nextDouble() - 0.5) * Math.PI * 0.8;
                    Vec3 dir = new Vec3(Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch));
                    drawDilutedRay(consumer, mat, vfx.end, vfx.end.add(dir.scale(vfx.radius * (0.4 + 0.7 * prog))),
                            0.18f * fade, 255, 200, 90, 255, 255, 240, alpha, camPos);
                }
            } else if ("aon_tia_trail".equals(vfx.spellId)) {
                drawDilutedRay(consumer, mat, vfx.start, vfx.end, 0.22f * fade, 130, 235, 255, 255, 245, 200, alpha, camPos);
            } else if ("aon_ien_heal".equals(vfx.spellId)) {
                for (int k = 0; k < 3; k++) {
                    float h = prog * 2.2f + k * 0.4f;
                    drawRing3D(consumer, mat, vfx.start.add(0, h, 0), 0.7f + k * 0.35f, 0.08f, 18, 255, 235, 135, alpha);
                }
            }
            poseStack.popPose();
        }
    }

    private static class ActiveVfx {
        final String spellId;
        final Vec3 start;
        final Vec3 end;
        final float radius;
        final int durationTicks;
        final long seed;
        int ageTicks = 0;

        private BarrierPlane.Contact arrival;
        private boolean arrived;

        // A closed facet can stop the shot and then fall away. Do not extend
        // the fading burst through its old impact just because the hole is new.
        BarrierPlane.Contact largeContact(Vec3 look, float partial) {
            if (!arrived) {
                arrival = BarrierPlane.first(Minecraft.getInstance().level, null, start,
                        end.add(look.scale(.05)), partial, com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_HIT_RADIUS.get());
                arrived = ageTicks >= BeamTiming.BURST_TICKS && "zoltraak_large".equals(spellId);
            }
            return arrival;
        }

        ActiveVfx(String spellId, Vec3 start, Vec3 end, float radius, int durationTicks, long seed) {
            this.spellId = spellId;
            this.start = start;
            this.end = end;
            this.radius = radius;
            this.durationTicks = durationTicks;
            this.seed = seed;
        }
    }
}
