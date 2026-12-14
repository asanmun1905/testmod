package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.spell.DefensiveBarrierSpell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Renderizador de la barrera hexagonal mágica de Frieren.
 * Gran escudo de panal con forma irregular que cubre al jugador de frente,
 * fiel a la representación canónica de la anime.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class BarrierLevelRenderer {

    public static final ResourceLocation HEX_CELL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/hex_barrier_cell.png");

    private static final RenderType BARRIER_RENDER_TYPE =
            RenderType.entityTranslucentCull(HEX_CELL_TEXTURE);

    private static final RenderType BARRIER_GLOW_TYPE =
            RenderType.eyes(HEX_CELL_TEXTURE);

    // Malla hexagonal grande e irregular - cubre bien al jugador (~80 hexágonos)
    // Formato: {columna, fila}  - diseño tipo panal flat-topped
    // La irregularidad en los bordes da aspecto orgánico/mágico como en la serie
    private static final List<int[]> SHIELD_CELLS = new ArrayList<>();

    static {
        // ========= NÚCLEO CENTRAL AMPLIADO =========
        // Columna -5 (extremo izquierdo, borde irregular)
        SHIELD_CELLS.add(new int[]{-5, -1});
        SHIELD_CELLS.add(new int[]{-5,  0});
        SHIELD_CELLS.add(new int[]{-5,  1});

        // Columna -4 (borde izquierdo con protuberancia)
        SHIELD_CELLS.add(new int[]{-4, -2});
        SHIELD_CELLS.add(new int[]{-4, -1});
        SHIELD_CELLS.add(new int[]{-4,  0});
        SHIELD_CELLS.add(new int[]{-4,  1});
        SHIELD_CELLS.add(new int[]{-4,  2});
        // Muesca inferior izquierda (omitimos -4,3 para irregularidad)

        // Columna -3
        SHIELD_CELLS.add(new int[]{-3, -3});
        SHIELD_CELLS.add(new int[]{-3, -2});
        SHIELD_CELLS.add(new int[]{-3, -1});
        SHIELD_CELLS.add(new int[]{-3,  0});
        SHIELD_CELLS.add(new int[]{-3,  1});
        SHIELD_CELLS.add(new int[]{-3,  2});
        SHIELD_CELLS.add(new int[]{-3,  3});

        // Columna -2 (columna alta con cuerno superior izquierdo)
        SHIELD_CELLS.add(new int[]{-2, -4});
        SHIELD_CELLS.add(new int[]{-2, -3});
        SHIELD_CELLS.add(new int[]{-2, -2});
        SHIELD_CELLS.add(new int[]{-2, -1});
        SHIELD_CELLS.add(new int[]{-2,  0});
        SHIELD_CELLS.add(new int[]{-2,  1});
        SHIELD_CELLS.add(new int[]{-2,  2});
        SHIELD_CELLS.add(new int[]{-2,  3});
        SHIELD_CELLS.add(new int[]{-2,  4});

        // Columna -1 (columna central izquierda, con extensión)
        SHIELD_CELLS.add(new int[]{-1, -4});
        SHIELD_CELLS.add(new int[]{-1, -3});
        SHIELD_CELLS.add(new int[]{-1, -2});
        SHIELD_CELLS.add(new int[]{-1, -1});
        SHIELD_CELLS.add(new int[]{-1,  0});
        SHIELD_CELLS.add(new int[]{-1,  1});
        SHIELD_CELLS.add(new int[]{-1,  2});
        SHIELD_CELLS.add(new int[]{-1,  3});
        SHIELD_CELLS.add(new int[]{-1,  4});
        // Cuerno inferior izquierdo
        SHIELD_CELLS.add(new int[]{-1,  5});

        // Columna 0 (columna central, ligeramente hendida en extremos)
        SHIELD_CELLS.add(new int[]{ 0, -4});
        SHIELD_CELLS.add(new int[]{ 0, -3});
        SHIELD_CELLS.add(new int[]{ 0, -2});
        SHIELD_CELLS.add(new int[]{ 0, -1});
        SHIELD_CELLS.add(new int[]{ 0,  0});
        SHIELD_CELLS.add(new int[]{ 0,  1});
        SHIELD_CELLS.add(new int[]{ 0,  2});
        SHIELD_CELLS.add(new int[]{ 0,  3});
        SHIELD_CELLS.add(new int[]{ 0,  4});

        // Columna +1 (columna central derecha)
        SHIELD_CELLS.add(new int[]{ 1, -5}); // cuerno superior derecho
        SHIELD_CELLS.add(new int[]{ 1, -4});
        SHIELD_CELLS.add(new int[]{ 1, -3});
        SHIELD_CELLS.add(new int[]{ 1, -2});
        SHIELD_CELLS.add(new int[]{ 1, -1});
        SHIELD_CELLS.add(new int[]{ 1,  0});
        SHIELD_CELLS.add(new int[]{ 1,  1});
        SHIELD_CELLS.add(new int[]{ 1,  2});
        SHIELD_CELLS.add(new int[]{ 1,  3});
        SHIELD_CELLS.add(new int[]{ 1,  4});

        // Columna +2 (borde derecho alto)
        SHIELD_CELLS.add(new int[]{ 2, -4});
        SHIELD_CELLS.add(new int[]{ 2, -3});
        SHIELD_CELLS.add(new int[]{ 2, -2});
        SHIELD_CELLS.add(new int[]{ 2, -1});
        SHIELD_CELLS.add(new int[]{ 2,  0});
        SHIELD_CELLS.add(new int[]{ 2,  1});
        SHIELD_CELLS.add(new int[]{ 2,  2});
        SHIELD_CELLS.add(new int[]{ 2,  3});
        // Muesca (omitimos 2,4 para borde irregular derecho)

        // Columna +3
        SHIELD_CELLS.add(new int[]{ 3, -3});
        SHIELD_CELLS.add(new int[]{ 3, -2});
        SHIELD_CELLS.add(new int[]{ 3, -1});
        SHIELD_CELLS.add(new int[]{ 3,  0});
        SHIELD_CELLS.add(new int[]{ 3,  1});
        SHIELD_CELLS.add(new int[]{ 3,  2});
        SHIELD_CELLS.add(new int[]{ 3,  3});

        // Columna +4 (borde derecho, irregular)
        SHIELD_CELLS.add(new int[]{ 4, -2});
        SHIELD_CELLS.add(new int[]{ 4, -1});
        SHIELD_CELLS.add(new int[]{ 4,  0});
        SHIELD_CELLS.add(new int[]{ 4,  1});
        SHIELD_CELLS.add(new int[]{ 4,  2});

        // Columna +5 (extremo derecho, pequeño saliente)
        SHIELD_CELLS.add(new int[]{ 5, -1});
        SHIELD_CELLS.add(new int[]{ 5,  0});
        SHIELD_CELLS.add(new int[]{ 5,  1});
    }

    // Tiempo global para animación de pulso de la barrera
    private static long lastRenderTime = 0;
    private static float pulsePhase = 0.0f;

    // Hexágonos desprendidos al recibir daño / perder maná
    static void clearEffects() {
        OPENED.clear();
        lastRenderTime = 0;
        LAST_INTEGRITY.clear();
        DETACHED_HEXES.clear();
    }

    private static final java.util.Map<Integer, Integer> OPENED = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Float> LAST_INTEGRITY = new java.util.concurrent.ConcurrentHashMap<>();
    private static final List<DetachedHex> DETACHED_HEXES = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static class DetachedHex {
        Vec3 pos;
        Vec3 vel;
        float yaw, pitch, rotSpeed;
        float age, maxAge;

        DetachedHex(Vec3 pos, Vec3 vel, float yaw, float pitch, float rotSpeed) {
            this.pos = pos;
            this.vel = vel;
            this.yaw = yaw;
            this.pitch = pitch;
            this.rotSpeed = rotSpeed;
            this.age = 0.0f;
            this.maxAge = 0.95f;
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        // Avanzar animación de pulso y física de hexágonos desprendidos
        long now = System.currentTimeMillis();
        float dt = (now - lastRenderTime) / 1000.0f;
        if (lastRenderTime == 0 || dt > 0.25f) dt = 0.016f;
        lastRenderTime = now;
        if (mc.isPaused()) dt = 0;
        OPENED.keySet().removeIf(id -> {
            var entity = mc.level.getEntity(id);
            boolean active = entity instanceof Player p ? DefensiveBarrierSpell.isBarrierActive(p.getUUID())
                    : entity instanceof com.frieren.magic.entity.SpellCasterDummyEntity d && d.isDefensiveBarrierActive();
            if (!active) LAST_INTEGRITY.remove(id);
            return !active;
        });
        pulsePhase = (pulsePhase + dt * 1.8f) % ((float)(Math.PI * 2));

        updateDetachedHexes(dt);

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(BARRIER_RENDER_TYPE);
        for (Player player : mc.level.players()) {
            if (DefensiveBarrierSpell.isBarrierActive(player.getUUID())) {
                float integrity = getEntityBarrierIntegrity(mc, player);
                renderPlayerHexBarrier(player, camPos, poseStack, consumer, partialTick, false, integrity, true);
            }
        }
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy && dummy.isDefensiveBarrierActive()) {
                renderPlayerHexBarrier(dummy, camPos, poseStack, consumer, partialTick, false, dummy.getBarrierIntegrity(), true);
            }
        }
        renderDetachedHexes(poseStack, consumer, camPos, false);
        bufferSource.endBatch(BARRIER_RENDER_TYPE);

        VertexConsumer glowConsumer = bufferSource.getBuffer(BARRIER_GLOW_TYPE);
        for (Player player : mc.level.players()) {
            if (DefensiveBarrierSpell.isBarrierActive(player.getUUID())) {
                float integrity = getEntityBarrierIntegrity(mc, player);
                renderPlayerHexBarrier(player, camPos, poseStack, glowConsumer, partialTick, true, integrity, false);
            }
        }
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy && dummy.isDefensiveBarrierActive()) {
                renderPlayerHexBarrier(dummy, camPos, poseStack, glowConsumer, partialTick, true, dummy.getBarrierIntegrity(), false);
            }
        }
        renderDetachedHexes(poseStack, glowConsumer, camPos, true);
        bufferSource.endBatch(BARRIER_GLOW_TYPE);
    }

    private static float getEntityBarrierIntegrity(Minecraft mc, Player player) {
        if (mc.player != null && mc.player.getUUID().equals(player.getUUID())) {
            float max = com.frieren.magic.client.ClientManaData.getMaxMana();
            if (max > 0.0f) {
                return Mth.clamp(com.frieren.magic.client.ClientManaData.getCurrentMana() / max, 0.0f, 1.0f);
            }
        }
        return 1.0f;
    }

    private static void updateDetachedHexes(float dt) {
        for (DetachedHex h : DETACHED_HEXES) {
            h.age += dt;
            if (h.age >= h.maxAge) {
                DETACHED_HEXES.remove(h);
                continue;
            }
            h.vel = h.vel.add(0.0, -7.5 * dt, 0.0);
            h.pos = h.pos.add(h.vel.scale(dt));
            h.pitch += h.rotSpeed * dt;
            h.yaw += h.rotSpeed * 0.6f * dt;
        }
    }

    private static void renderDetachedHexes(PoseStack poseStack, VertexConsumer consumer, Vec3 camPos, boolean glowPass) {
        if (DETACHED_HEXES.isEmpty()) return;
        float R = 0.22f;
        float H = (float) (Math.sqrt(3.0) * R);
        for (DetachedHex h : DETACHED_HEXES) {
            float lifeFrac = 1.0f - (h.age / h.maxAge);
            int alpha = Mth.clamp((int) ((glowPass ? 115 : 195) * lifeFrac), 0, 255);
            if (alpha <= 4) continue;
            poseStack.pushPose();
            poseStack.translate(h.pos.x - camPos.x, h.pos.y - camPos.y, h.pos.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(h.yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(h.pitch));
            drawHexCell(poseStack.last().pose(), consumer, 0f, 0f, 0f, R, H,
                    glowPass ? 120 : 195, glowPass ? 235 : 230, 255, alpha);
            poseStack.popPose();
        }
    }

    private static float cellThreshold(int c, int r) {
        int hash = (c * 73856093) ^ (r * 19349663);
        hash = ((hash >>> 16) ^ hash) * 0x45d9f3b;
        hash = ((hash >>> 16) ^ hash);
        // Celdas exteriores se desprenden primero, núcleo central aguanta más
        float dist = (float) Math.sqrt(c * c + r * r) / 5.5f;
        float rnd = ((hash & 0xFFFF) / 65535.0f);
        return Mth.clamp(0.10f + 0.55f * (1.0f - Math.min(1.0f, dist)) + 0.35f * rnd, 0.05f, 0.98f);
    }

    private static void renderPlayerHexBarrier(net.minecraft.world.entity.LivingEntity player, Vec3 camPos, PoseStack poseStack,
                                               VertexConsumer consumer, float partialTick, boolean glowPass,
                                               float integrity, boolean trackDetachment) {
        double eyeX = Mth.lerp(partialTick, player.xOld, player.getX());
        double eyeY = Mth.lerp(partialTick, player.yOld, player.getY()) + player.getEyeHeight();
        double eyeZ = Mth.lerp(partialTick, player.zOld, player.getZ());

        float yaw = player.getViewYRot(partialTick);
        float pitch = player.getViewXRot(partialTick);

        float f = -yaw * ((float)Math.PI / 180F) - (float)Math.PI;
        float f1 = -pitch * ((float)Math.PI / 180F);
        float f2 = -Mth.cos(f1);
        float f3 = Mth.sin(f1);
        Vec3 look = new Vec3(Mth.sin(f) * f2, f3, Mth.cos(f) * f2).normalize();

        // Distancia mayor para que la barrera quede más delante del jugador y se vea completa
        double dist = 2.1;
        double bx = eyeX + (look.x * dist) - camPos.x;
        double by = eyeY + (look.y * dist) - camPos.y;
        double bz = eyeZ + (look.z * dist) - camPos.z;

        poseStack.pushPose();
        poseStack.translate(bx, by, bz);

        // Alineado a la vista del jugador (siempre enfrentado a la cámara)
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw + 180.0f));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));

        Matrix4f mat = poseStack.last().pose();

        // === GEOMETRÍA DE PANAL FLAT-TOPPED GRANDE ===
        // Radio de cada hexágono - MÁS GRANDE para cubrir más pantalla
        float R = 0.22f;
        float H = (float)(Math.sqrt(3.0) * R);  // altura de cada celda ~0.381
        float colSpacing = 1.5f * R;             // distancia horizontal ~0.330
        float rowSpacing = H;                    // distancia vertical ~0.381

        // Pulso suave de brillo/transparencia (más débil e inestable con poca integridad)
        float pulse = 0.5f + 0.5f * Mth.sin(pulsePhase);
        float stability = 0.45f + 0.55f * integrity;
        int alpha = glowPass ? (int)((95 + pulse * 55) * stability) : (int)((155 + pulse * 60) * stability);
        // Color: cian/azul cielo luminoso (como en Frieren)
        int red = glowPass ? 120 : (int)(180 + pulse * 50);
        int green = glowPass ? 235 : (int)(220 + pulse * 35);
        int blue = 255;

        int opened = OPENED.computeIfAbsent(player.getId(), id -> player.tickCount);
        float age = player.tickCount - opened + partialTick;
        float prevIntegrity = trackDetachment ? LAST_INTEGRITY.computeIfAbsent(player.getId(), id -> integrity) : integrity;
        boolean droppedEnough = trackDetachment && (integrity < prevIntegrity - 0.003f);
        if (droppedEnough) {
            LAST_INTEGRITY.put(player.getId(), integrity);
        } else if (trackDetachment && integrity > prevIntegrity + 0.02f) {
            LAST_INTEGRITY.put(player.getId(), integrity);
        }

        Vec3 barrierWorldCenter = new Vec3(eyeX + look.x * dist, eyeY + look.y * dist, eyeZ + look.z * dist);
        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 bRight = look.cross(worldUp).normalize();
        Vec3 bUp = bRight.cross(look).normalize();

        for (int[] cell : SHIELD_CELLS) {
            int c = cell[0];
            int r = cell[1];

            float cx = c * colSpacing;
            // Offset vertical para hexágonos en columnas impares (panal real)
            float cy = r * rowSpacing + ((Math.abs(c) % 2 == 1) ? (rowSpacing * 0.5f) : 0.0f);

            // Curvatura convexa del domo (efecto 3D sutil)
            float distFromCenter = (float)Math.sqrt(cx * cx + cy * cy);
            float cz = -distFromCenter * distFromCenter * 0.035f;

            // Desprendimiento progresivo de hexágonos conforme baja el maná/integridad
            float thresh = cellThreshold(c, r);
            float presence = Mth.clamp((integrity - (1.0f - thresh) * 0.92f) / 0.12f, 0.0f, 1.0f);
            if (droppedEnough && DETACHED_HEXES.size() < 96) {
                float prevPresence = Mth.clamp((prevIntegrity - (1.0f - thresh) * 0.92f) / 0.12f, 0.0f, 1.0f);
                if (prevPresence > 0.35f && presence <= 0.35f) {
                    Vec3 cellWorld = barrierWorldCenter.add(bRight.scale(cx)).add(bUp.scale(cy));
                    Vec3 outVel = look.scale(0.8 + (c & 1) * 0.6).add(bRight.scale(cx * 0.7)).add(0, 0.7, 0);
                    DETACHED_HEXES.add(new DetachedHex(cellWorld, outVel, -yaw + 180.0f, -pitch, (c + r) * 95.0f + 160.0f));
                }
            }
            if (presence <= 0.08f) continue;

            // Stagger the facets from the centre out, with a short glint on each leading edge.
            float open = Mth.clamp((age - distFromCenter * 1.65f) / 2.4f, 0, 1);
            if (open <= 0) continue;
            float size = 1 - (1 - open) * (1 - open);
            float glint = 4 * open * (1 - open);
            int opacity = Math.min(255, (int) ((alpha * (glowPass ? 0.62f : 0.88f) + 115 * glint) * presence * size));
            drawHexCell(mat, consumer, cx, cy, cz, R * size, H * size,
                    (int) Mth.lerp(glint, (float) red, 255f), green, blue, opacity);
        }

        poseStack.popPose();
    }

    /**
     * Dibuja una celda hexagonal como quad rectangular con textura de hexágono.
     * Las celdas exteriores tienen alpha ligeramente menor para efecto de degradado en bordes.
     */
    private static void drawHexCell(Matrix4f mat, VertexConsumer consumer,
                                     float cx, float cy, float cz,
                                     float r, float h,
                                     int red, int green, int blue, int alpha) {
        // Reducir alpha en las celdas del borde exterior para efecto degradado
        float distFromCenter = (float)Math.sqrt(cx * cx + cy * cy);
        float edgeFactor = Math.max(0.0f, 1.0f - distFromCenter / 1.5f);
        int cellAlpha = (int)(alpha * (0.6f + edgeFactor * 0.4f));

        float x0 = cx - r;
        float x1 = cx + r;
        float y0 = cy - (h * 0.5f);
        float y1 = cy + (h * 0.5f);

        int light = 0xF000F0; // FullBright emissivo
        int overlay = OverlayTexture.NO_OVERLAY;

        // Cara frontal
        consumer.addVertex(mat, x0, y0, cz).setColor(red, green, blue, cellAlpha).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(mat, x1, y0, cz).setColor(red, green, blue, cellAlpha).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(mat, x1, y1, cz).setColor(red, green, blue, cellAlpha).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(mat, x0, y1, cz).setColor(red, green, blue, cellAlpha).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);

        // Cara trasera (visible desde detrás)
        consumer.addVertex(mat, x0, y1, cz).setColor(red, green, blue, cellAlpha).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
        consumer.addVertex(mat, x1, y1, cz).setColor(red, green, blue, cellAlpha).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
        consumer.addVertex(mat, x1, y0, cz).setColor(red, green, blue, cellAlpha).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
        consumer.addVertex(mat, x0, y0, cz).setColor(red, green, blue, cellAlpha).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
    }
}
