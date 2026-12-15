package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.spell.DefensiveBarrierSpell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import com.frieren.magic.spell.BarrierPlane;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;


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

    private static final RenderType BARRIER_RENDER_TYPE = com.frieren.magic.client.FrierenShaders.BARRIER;

    // Tiempo global para animación de pulso de la barrera
    private static long lastRenderTime = 0;
    private static float pulsePhase = 0.0f;

    // Hexágonos desprendidos al recibir daño / perder maná
    static void clearEffects() {
        DefensiveBarrierSpell.clearClientBarriers();
        OPENED.clear();
        lastRenderTime = 0;
        LAST_HOLES.clear();
        LAST_INTEGRITY.clear();
        DETACHED_HEXES.clear();
    }

    private static final java.util.Map<Integer, Integer> OPENED = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Long> LAST_HOLES = new java.util.HashMap<>();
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
            this.maxAge = 1.18f;
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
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
            boolean active = entity instanceof Player p ? DefensiveBarrierSpell.clientActive(p.getUUID())
                    : entity instanceof com.frieren.magic.entity.SpellCasterDummyEntity d && d.isDefensiveBarrierActive();
            if (!active) { LAST_INTEGRITY.remove(id); LAST_HOLES.remove(id); }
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
            if (DefensiveBarrierSpell.clientActive(player.getUUID())) {
                float integrity = DefensiveBarrierSpell.integrity(player);
                renderPlayerHexBarrier(player, camPos, poseStack, consumer, partialTick, integrity);
            }
        }
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy && dummy.isDefensiveBarrierActive()) {
                renderPlayerHexBarrier(dummy, camPos, poseStack, consumer, partialTick, dummy.getBarrierIntegrity());
            }
        }
        renderDetachedHexes(poseStack, consumer, camPos);
        bufferSource.endBatch(BARRIER_RENDER_TYPE);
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

    private static void renderDetachedHexes(PoseStack poseStack, VertexConsumer consumer, Vec3 camPos) {
        if (DETACHED_HEXES.isEmpty()) return;
        float R = BarrierPlane.RADIUS;
        float H = (float) (Math.sqrt(3.0) * R);
        for (DetachedHex h : DETACHED_HEXES) {
            float lifeFrac = 1.0f - (h.age / h.maxAge);
            int alpha = Mth.clamp((int) (235 * Math.min(1, lifeFrac * 2.25f)), 0, 255);
            if (alpha <= 4) continue;
            poseStack.pushPose();
            poseStack.translate(h.pos.x - camPos.x, h.pos.y - camPos.y, h.pos.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(h.yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(h.pitch));
            // Green identifies each half of a broken facet in barrier.fsh.
            for (int half : new int[]{-1, 1}) {
                float split = Math.min(1, h.age * 2);
                drawHexCell(poseStack.last().pose(), consumer, half * R * split * .55f,
                        half * H * split * .21f, 0, R, H, 175, half < 0 ? 32 : 96, 255, alpha);
            }
            poseStack.popPose();
        }
    }

    private static void renderPlayerHexBarrier(net.minecraft.world.entity.LivingEntity player, Vec3 camPos, PoseStack poseStack,
                                               VertexConsumer consumer, float partialTick, float integrity) {
        var plane = BarrierPlane.of(player, partialTick);
        var center = plane.center().subtract(camPos);
        float yaw = 180 - player.getViewYRot(partialTick);
        float pitch = -player.getViewXRot(partialTick);
        poseStack.pushPose();
        poseStack.translate(center.x, center.y, center.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        int opened = OPENED.computeIfAbsent(player.getId(), id -> player.tickCount);
        float age = player.tickCount - opened + partialTick;
        Long holes = LAST_HOLES.put(player.getId(), plane.broken());
        Float previous = LAST_INTEGRITY.put(player.getId(), integrity);
        for (var cell : BarrierPlane.CELLS) {
            float cx = cell.x(), cy = cell.y();
            float presence = plane.presence(cell);
            if (previous != null && holes != null && (holes & cell.bit()) == 0 && cell.presence(previous) > .35f && presence <= .35f && DETACHED_HEXES.size() < 96) {
                Vec3 offset = plane.right().scale(cx).add(plane.up().scale(cy));
                DETACHED_HEXES.add(new DetachedHex(plane.center().add(offset),
                        plane.normal().scale(-1.3).add(offset.scale(1.6)).add(0, 1.6, 0), yaw, pitch, cx * 120 + cy * 95));
            }
            if (presence <= .08f) continue;
            float wave = Math.max(0, 1 - Math.abs(age - (float)Math.hypot(cx, cy) * 1.5f - 1) / 2);
            wave = Math.max(wave, SpellEffectRenderer.barrierPulse(
                    plane.center().add(plane.right().scale(cx)).add(plane.up().scale(cy)), partialTick));
            int alpha = Math.min(255, (int)((223 + 14 * Mth.sin(pulsePhase + cy) + 32 * wave) * presence));
            boolean cracked = presence < .82f;
            if (plane.broken() != 0) {
                for (var other : BarrierPlane.CELLS) {
                    if ((plane.broken() & other.bit()) != 0 && Math.hypot(cx - other.x(), cy - other.y()) < .57) {
                        cracked = true;
                        break;
                    }
                }
            }
            drawHexCell(poseStack.last().pose(), consumer, cx, cy, 0, BarrierPlane.RADIUS, BarrierPlane.HEIGHT,
                    (int)(147 + wave * 105), cracked ? 164 : 252, 255, alpha);
        }
        poseStack.popPose();
    }

    private static void drawHexCell(Matrix4f mat, VertexConsumer consumer, float cx, float cy, float z,
                                    float radius, float height, int red, int green, int blue, int alpha) {
        // Padding lets the outer glow extend beyond the mathematical edge.
        float w = radius * 1.18f, h = height * .59f;
        consumer.addVertex(mat, cx-w, cy-h, z).setColor(red,green,blue,alpha).setUv(0,0);
        consumer.addVertex(mat, cx+w, cy-h, z).setColor(red,green,blue,alpha).setUv(1,0);
        consumer.addVertex(mat, cx+w, cy+h, z).setColor(red,green,blue,alpha).setUv(1,1);
        consumer.addVertex(mat, cx-w, cy+h, z).setColor(red,green,blue,alpha).setUv(0,1);
    }
}
