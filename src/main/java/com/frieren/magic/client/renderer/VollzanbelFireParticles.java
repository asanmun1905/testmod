package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.spell.BarrierPlane;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Sistema de partículas físicas en estilo anime cel para Vollzanbel:
 * - Lenguas de fuego (spritesheet 4x4 a 12 fps) con velocidad en cono, drag, flotabilidad y turbulencia.
 * - Brasas pesadas con gravedad y rebote contra bloques.
 * - Splash tangencial y chispas blancas de velocidad al impactar con bloques o entidades.
 */
public class VollzanbelFireParticles {

    private static final ResourceLocation FLAME_SHEET_TEX =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/vollzanbel_flame_sheet.png");

    private static final RenderType FLAME_NORMAL_TYPE =
            RenderType.entityTranslucent(FLAME_SHEET_TEX);

    private static final RenderType FLAME_ADDITIVE_TYPE =
            RenderType.eyes(FLAME_SHEET_TEX);

    private static final Map<UUID, List<FireParticle>> PLAYER_PARTICLES = new ConcurrentHashMap<>();
    private static final Random RNG = new Random();

    public enum Kind {
        FLAME_DARK,
        FLAME_BRIGHT,
        SPLASH_FLAME,
        HEAVY_EMBER,
        VELOCITY_STREAK
    }

    private static class FireParticle {
        final Kind kind;
        BarrierPlane shield;
        Vec3 pos;
        Vec3 prevPos;
        Vec3 vel;
        float size;
        float maxLife;
        float life;
        float seed;
        int frameOffset;
        int bounces = 0;

        FireParticle(Kind kind, Vec3 pos, Vec3 vel, float size, float maxLife, float seed, int frameOffset) {
            this.kind = kind;
            this.pos = pos;
            this.prevPos = pos;
            this.vel = vel;
            this.size = size;
            this.maxLife = maxLife;
            this.life = 0.0f;
            this.seed = seed;
            this.frameOffset = frameOffset;
        }
    }

    public static void clearAll() {
        PLAYER_PARTICLES.clear();
    }

    private static float getQualityScale() {
        String q = ModConfig.VOLLZANBEL_QUALITY.get();
        if ("LOW".equalsIgnoreCase(q)) return 0.45f;
        if ("MEDIUM".equalsIgnoreCase(q)) return 0.75f;
        return 1.0f;
    }

    /**
     * Genera partículas de fuego desde el cono y el punto de impacto en cada tick de cliente.
     */
    public static void spawnForCone(UUID playerId, Vec3 start, Vec3 look, Vec3 end,
                                    boolean hasImpact, Vec3 impactNormal, float pulseWave, BarrierPlane shield) {
        float qScale = getQualityScale();
        int maxPerTick = Math.max(2, Math.round(ModConfig.VOLLZANBEL_MAX_PARTICLES_PER_TICK.get() * qScale));
        int maxPerPlayer = Math.max(20, Math.round(ModConfig.VOLLZANBEL_MAX_PARTICLES_PER_PLAYER.get() * qScale));

        List<FireParticle> list = PLAYER_PARTICLES.computeIfAbsent(playerId, k -> new CopyOnWriteArrayList<>());
        if (list.size() >= maxPerPlayer) return;

        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        float focusRadius = ModConfig.VOLLZANBEL_FOCUS_RADIUS.get().floatValue();
        double halfAngleRad = Math.toRadians(ModConfig.VOLLZANBEL_CONE_HALF_ANGLE.get());
        double tanHalf = Math.tan(halfAngleRad);
        double coneLen = start.distanceTo(end);
        if (coneLen < 0.65) return;

        int first = list.size();
        int spawned = 0;
        int targetCount = Math.min(maxPerTick, maxPerPlayer - list.size());

        // 1. Lenguas cel que se desprenden de la superficie del cono
        int tongueBudget = Math.max(1, (int) (targetCount * 0.55f));
        for (int i = 0; i < tongueBudget && spawned < targetCount; i++) {
            double along = coneLen * (0.25 + RNG.nextDouble() * 0.60);
            double coneR = focusRadius + along * tanHalf;
            double ang = RNG.nextDouble() * Math.PI * 2.0;
            Vec3 radial = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
            Vec3 pPos = start.add(look.scale(along)).add(radial.scale(coneR * (0.75 + RNG.nextDouble() * 0.35)));

            double speed = 0.42 + RNG.nextDouble() * 0.38 + pulseWave * 0.25;
            Vec3 pVel = look.scale(speed).add(radial.scale(0.06 + RNG.nextDouble() * 0.11));

            Kind kind = (RNG.nextFloat() < 0.32f) ? Kind.FLAME_DARK : Kind.FLAME_BRIGHT;
            float size = (0.09f + RNG.nextFloat() * 0.12f) * (0.85f + 0.35f * pulseWave);
            float maxLife = 5.0f + RNG.nextFloat() * 5.0f;
            list.add(new FireParticle(kind, pPos, pVel, size, maxLife, RNG.nextFloat() * 100.0f, RNG.nextInt(16)));
            spawned++;
        }

        // 2. Líneas de velocidad blancas en la dirección del avance
        int streakBudget = Math.max(1, (int) (targetCount * 0.20f));
        for (int i = 0; i < streakBudget && spawned < targetCount; i++) {
            double along = coneLen * (0.20 + RNG.nextDouble() * 0.55);
            double coneR = focusRadius + along * tanHalf;
            double ang = RNG.nextDouble() * Math.PI * 2.0;
            Vec3 radial = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
            Vec3 pPos = start.add(look.scale(along)).add(radial.scale(coneR * (0.4 + RNG.nextDouble() * 0.65)));
            Vec3 pVel = look.scale(0.95 + RNG.nextDouble() * 0.55);
            list.add(new FireParticle(Kind.VELOCITY_STREAK, pPos, pVel, 0.045f, 5.0f + RNG.nextFloat() * 4.0f, RNG.nextFloat() * 50f, 0));
            spawned++;
        }

        // 3. Brasas pesadas (gravedad + rebote)
        if (spawned < targetCount && RNG.nextFloat() < 0.65f) {
            double along = Math.min(coneLen * 0.5, 1.5 + RNG.nextDouble() * 3.0);
            double coneR = focusRadius + along * tanHalf;
            double ang = RNG.nextDouble() * Math.PI * 2.0;
            Vec3 radial = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
            Vec3 pPos = start.add(look.scale(along)).add(radial.scale(coneR * 0.8));
            Vec3 pVel = look.scale(0.35 + RNG.nextDouble() * 0.25).add(radial.scale(0.12)).add(0, 0.08, 0);
            list.add(new FireParticle(Kind.HEAVY_EMBER, pPos, pVel, 0.09f + RNG.nextFloat() * 0.06f, 22.0f + RNG.nextFloat() * 16.0f, RNG.nextFloat() * 40f, 0));
            spawned++;
        }

        // 4. Splash de impacto cuando el cono choca contra bloques
        if (hasImpact && impactNormal != null) {
            Vec3 n = impactNormal.normalize();
            Vec3 tU = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 tang1 = n.cross(tU).normalize();
            Vec3 tang2 = n.cross(tang1).normalize();
            while (spawned < targetCount) {
                double ang = RNG.nextDouble() * Math.PI * 2.0;
                Vec3 splashDir = tang1.scale(Math.cos(ang)).add(tang2.scale(Math.sin(ang)));
                Vec3 pPos = end.add(n.scale(0.08));
                if (shield != null) {
                    var facet = shield.at(end);
                    if (facet == null) break;
                    pPos = pPos.add(splashDir.scale(.13));
                }
                Vec3 pVel = splashDir.scale(0.22 + RNG.nextDouble() * 0.28).add(n.scale(0.06 + RNG.nextDouble() * 0.08));
                list.add(new FireParticle(Kind.SPLASH_FLAME, pPos, pVel, 0.18f + RNG.nextFloat() * 0.24f,
                        (shield == null ? 5f : 2f) + RNG.nextFloat() * 4f, RNG.nextFloat() * 80f, RNG.nextInt(16)));
                spawned++;
            }
        }
        if (shield != null) for (int i=list.size()-1; i>=first; i--) {
            FireParticle p = list.get(i);
            p.shield = shield;
            if (shield.intersect(start,p.pos)!=null) list.remove(i);
        }
    }

    /**
     * Actualiza física de todas las partículas activas (drag, flotabilidad, turbulencia, gravedad y colisiones).
     */
    public static void tick(Level level) {
        if (level == null || PLAYER_PARTICLES.isEmpty()) return;

        Iterator<Map.Entry<UUID, List<FireParticle>>> mapIt = PLAYER_PARTICLES.entrySet().iterator();
        while (mapIt.hasNext()) {
            var entry = mapIt.next();
            List<FireParticle> list = entry.getValue();
            if (list.isEmpty()) {
                mapIt.remove();
                continue;
            }
            for (int i = list.size() - 1; i >= 0; i--) {
                FireParticle p = list.get(i);
                p.life += 1.0f;
                if (p.life >= p.maxLife) {
                    list.remove(i);
                    continue;
                }
                p.prevPos = p.pos;

                if (p.kind == Kind.HEAVY_EMBER) {
                    // Gravedad + resistencia del aire + colisión con rebote
                    p.vel = p.vel.scale(0.96).add(0, -0.042, 0);
                    Vec3 next = p.pos.add(p.vel);
                    BlockHitResult hit = level.clip(new ClipContext(p.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() != HitResult.Type.MISS) {
                        if (p.bounces >= 2) {
                            list.remove(i);
                            continue;
                        }
                        p.bounces++;
                        Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
                        double vn = p.vel.dot(n);
                        p.vel = p.vel.subtract(n.scale(1.55 * vn)).scale(0.55);
                        p.pos = hit.getLocation().add(n.scale(0.04));
                    } else {
                        p.pos = next;
                    }
                } else if (p.kind == Kind.VELOCITY_STREAK) {
                    p.vel = p.vel.scale(0.95);
                    p.pos = p.pos.add(p.vel);
                } else {
                    // Lenguas y splash: drag + flotabilidad + turbulencia por ruido
                    float t = p.life * 0.25f + p.seed;
                    double turbX = Math.sin(t * 1.7 + p.pos.z * 1.2) * 0.018;
                    double turbY = Math.cos(t * 1.3 + p.pos.x * 1.1) * 0.014;
                    double turbZ = Math.sin(t * 1.9 + p.pos.y * 1.3) * 0.018;
                    p.vel = p.vel.scale(0.89).add(turbX, 0.010 + turbY, turbZ);
                    Vec3 next = p.pos.add(p.vel);
                    if (p.kind == Kind.FLAME_BRIGHT && p.life > 2.0f && p.vel.lengthSqr() > 0.04) {
                        // Evitar que atraviesen bloques sólidos
                        BlockHitResult hit = level.clip(new ClipContext(p.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                        if (hit.getType() != HitResult.Type.MISS) {
                            Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
                            double vn = p.vel.dot(n);
                            p.vel = p.vel.subtract(n.scale(vn)).scale(0.75);
                            p.pos = hit.getLocation().add(n.scale(0.05));
                        } else {
                            p.pos = next;
                        }
                    } else {
                        p.pos = next;
                    }
                }
                if (p.shield != null && p.shield.intersect(p.prevPos, p.pos) != null) list.remove(i);
            }
        }
    }

    /**
     * Renderiza las partículas de fuego:
     * Pasada A (normal): lenguas oscuras (#0a0005 / #5a2d9c).
     * Pasada B (aditiva): lenguas rojas/filos (#ff2a3a / #ff9aa8), brasas y líneas de velocidad blancas.
     */
    public static void render(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack,
                              Vec3 camPos, float partialTick) {
        if (PLAYER_PARTICLES.isEmpty()) return;

        double maxRenderDistSq = ModConfig.VOLLZANBEL_PARTICLE_RENDER_DISTANCE.get();
        maxRenderDistSq *= maxRenderDistSq;
        int fps = Math.max(1, ModConfig.VOLLZANBEL_ANIMATION_FPS.get());
        float glow = ModConfig.VOLLZANBEL_GLOW_INTENSITY.get().floatValue();

        // Pasada A: lenguas oscuras sin glow
        VertexConsumer normalConsumer = bufferSource.getBuffer(FLAME_NORMAL_TYPE);
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();

        for (List<FireParticle> list : PLAYER_PARTICLES.values()) {
            for (FireParticle p : list) {
                if (p.kind != Kind.FLAME_DARK) continue;
                Vec3 pos = p.prevPos.lerp(p.pos, partialTick);
                if (pos.distanceToSqr(camPos) > maxRenderDistSq) continue;
                float ageFrac = Mth.clamp((p.life + partialTick) / p.maxLife, 0.0f, 1.0f);
                int alpha = Mth.clamp((int) ((1.0f - ageFrac) * 230.0f), 0, 255);
                if (alpha <= 6) continue;

                int frame = (p.frameOffset + (int) ((p.life + partialTick) * (fps / 20.0f))) % 16;
                float sz = p.size * (0.75f + 0.55f * ageFrac);
                drawSpriteBillboard(normalConsumer, mat, pos, p.vel, camPos, sz, frame, 33, 12, 72, alpha, true);
            }
        }
        poseStack.popPose();
        bufferSource.endBatch(FLAME_NORMAL_TYPE);

        // Pasada B: lenguas rojas, splash, brasas y líneas de velocidad blancas (aditivo)
        VertexConsumer addConsumer = bufferSource.getBuffer(FLAME_ADDITIVE_TYPE);
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f addMat = poseStack.last().pose();

        for (List<FireParticle> list : PLAYER_PARTICLES.values()) {
            for (FireParticle p : list) {
                if (p.kind == Kind.FLAME_DARK) continue;
                Vec3 pos = p.prevPos.lerp(p.pos, partialTick);
                if (pos.distanceToSqr(camPos) > maxRenderDistSq) continue;
                float ageFrac = Mth.clamp((p.life + partialTick) / p.maxLife, 0.0f, 1.0f);
                int alpha = Mth.clamp((int) ((1.0f - ageFrac) * 245.0f * Math.min(1.25f, glow)), 0, 255);
                if (alpha <= 6) continue;

                if (p.kind == Kind.VELOCITY_STREAK) {
                    // Usar el spritesheet de llama estirado en dirección del avance (evita cuadrados opacos)
                    int frame = (p.frameOffset + (int) ((p.life + partialTick) * (fps / 20.0f))) % 16;
                    drawSpriteBillboard(addConsumer, addMat, pos, p.vel, camPos, p.size * 3.0f, frame, 255, 219, 180, alpha, false);
                } else if (p.kind == Kind.HEAVY_EMBER) {
                    // Usar frame de brasa/llama pequeña del spritesheet RGBA con alfa real (carmesí puro, sin naranja)
                    float sz = p.size * 1.6f * (1.0f - ageFrac * 0.45f);
                    int frame = p.frameOffset % 16;
                    drawSpriteBillboard(addConsumer, addMat, pos, p.vel, camPos, sz, frame, 220, 0, 22, alpha, false);
                } else {
                    int frame = (p.frameOffset + (int) ((p.life + partialTick) * (fps / 20.0f))) % 16;
                    float sz = p.size * (1.0f - 0.65f * ageFrac);
                    int r = (p.kind == Kind.SPLASH_FLAME) ? 255 : 230;
                    int g = 32;
                    int b = 5;
                    drawSpriteBillboard(addConsumer, addMat, pos, p.vel, camPos, sz, frame, r, g, b, alpha, false);
                }
            }
        }
        poseStack.popPose();
        bufferSource.endBatch(FLAME_ADDITIVE_TYPE);
    }

    private static void drawSpriteBillboard(VertexConsumer consumer, Matrix4f mat,
                                            Vec3 pos, Vec3 vel, Vec3 camPos, float halfSize,
                                            int frame, int r, int g, int b, int alpha, boolean withOverlay) {
        Vec3 toCam = camPos.subtract(pos);
        if (toCam.lengthSqr() < 1e-6) toCam = new Vec3(0, 0, 1);
        toCam = toCam.normalize();

        // Alinear ligeramente la llama con su dirección de movimiento/subida
        Vec3 upDir = vel.lengthSqr() > 0.01 ? vel.normalize().add(0, 0.35, 0).normalize() : new Vec3(0, 1, 0);
        Vec3 right = upDir.cross(toCam);
        if (right.lengthSqr() < 1e-5) {
            right = toCam.cross(new Vec3(1, 0, 0));
        }
        right = right.normalize();
        Vec3 up = toCam.cross(right).normalize();

        int col = frame % 4;
        int row = frame / 4;
        float u0 = col * 0.25f;
        float u1 = u0 + 0.25f;
        float v0 = row * 0.25f;
        float v1 = v0 + 0.25f;

        Vec3 p0 = pos.subtract(right.scale(halfSize)).subtract(up.scale(halfSize));
        Vec3 p1 = pos.add(right.scale(halfSize)).subtract(up.scale(halfSize));
        Vec3 p2 = pos.add(right.scale(halfSize)).add(up.scale(halfSize));
        Vec3 p3 = pos.subtract(right.scale(halfSize)).add(up.scale(halfSize));

        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        addSpriteVertex(consumer, mat, p0, u0, v1, r, g, b, alpha, light, overlay);
        addSpriteVertex(consumer, mat, p1, u1, v1, r, g, b, alpha, light, overlay);
        addSpriteVertex(consumer, mat, p2, u1, v0, r, g, b, alpha, light, overlay);
        addSpriteVertex(consumer, mat, p3, u0, v0, r, g, b, alpha, light, overlay);
    }

    private static void drawStreakQuad(VertexConsumer consumer, Matrix4f mat,
                                       Vec3 a, Vec3 b, Vec3 camPos, float hw,
                                       int r, int g, int bl, int alpha) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-6) return;
        Vec3 toCam = camPos.subtract(a.add(b).scale(0.5));
        if (toCam.lengthSqr() < 1e-6) toCam = new Vec3(0, 1, 0);
        Vec3 side = dir.cross(toCam);
        if (side.lengthSqr() < 1e-6) side = dir.cross(new Vec3(1, 0, 0));
        side = side.normalize().scale(hw);

        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        addSpriteVertex(consumer, mat, a.subtract(side), 0.35f, 0.35f, r, g, bl, alpha, light, overlay);
        addSpriteVertex(consumer, mat, a.add(side), 0.65f, 0.35f, r, g, bl, alpha, light, overlay);
        addSpriteVertex(consumer, mat, b.add(side), 0.65f, 0.65f, r, g, bl, alpha, light, overlay);
        addSpriteVertex(consumer, mat, b.subtract(side), 0.35f, 0.65f, r, g, bl, alpha, light, overlay);
    }

    private static void addSpriteVertex(VertexConsumer consumer, Matrix4f mat, Vec3 p,
                                        float u, float v, int r, int g, int b, int a,
                                        int light, int overlay) {
        consumer.addVertex(mat, (float) p.x, (float) p.y, (float) p.z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(0, 1, 0);
    }
}
