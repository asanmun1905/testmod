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


import java.util.*;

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
        FRACTURES.clear();
        LAST_FACE.clear();
        CRACK_TIME.clear();
        lastRenderTime = 0;
        LAST_HOLES.clear();
        LAST_INTEGRITY.clear();
        SHARDS.clear();
    }

    private static final java.util.Map<Integer, Integer> OPENED = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Long> LAST_HOLES = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Float> LAST_INTEGRITY = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<UUID,Long> FRACTURES = new HashMap<>();
    private static final Map<Integer,float[]> CRACK_TIME = new HashMap<>();
    private static final List<Shard> SHARDS = new ArrayList<>();
    private static final int MAX_SHARDS = 384;

    private record Face(UUID owner, BarrierPlane plane, float yaw, float pitch) {}
    private static final Map<Integer,Face> LAST_FACE = new HashMap<>();

    public static void fractures(UUID owner, long mask, boolean shattered) {
        if (shattered) {
            for (Face face : LAST_FACE.values()) {
                if (!face.owner().equals(owner)) continue;
                for (var cell : BarrierPlane.CELLS) {
                    if (face.plane().presence(cell) > .08f)
                        shatter(face.plane(), cell, face.yaw(), face.pitch());
                }
            }
        }
        if (mask == 0) FRACTURES.remove(owner);
        else FRACTURES.put(owner, mask);
    }

    private static final class Shard {
        final Vec3 origin, velocity;
        final float yaw, pitch, spin, life;
        final int piece, seed;
        float age;

        Shard(BarrierPlane plane, Vec3 offset, float yaw, float pitch, int seed, int piece) {
            this.origin = plane.center().add(offset);
            this.yaw = yaw;
            this.pitch = pitch;
            this.seed = seed;
            this.piece = piece;
            var random = new Random(seed * 751L + piece * 13591L);
            double angle = seed * Math.PI * 2 / 255.0 + Math.atan2((piece & 2) == 0 ? -1 : 1,
                    (piece & 1) == 0 ? -1 : 1);
            Vec3 eject = plane.right().scale(Math.cos(angle)).add(plane.up().scale(Math.sin(angle)));
            velocity = plane.normal().scale(-.65 - random.nextDouble() * 1.4)
                    .add(offset.scale(.63)).add(eject.scale(.58 + random.nextDouble() * .85))
                    .add(0, .45 + random.nextDouble(), 0);
            life = .64f + random.nextFloat() * .58f;
            spin = (random.nextBoolean() ? 1 : -1) * (110 + random.nextFloat() * 230);
        }
    }

    private static void shatter(BarrierPlane plane, BarrierPlane.Cell cell, float yaw, float pitch) {
        if (SHARDS.size() + 4 > MAX_SHARDS) return;
        Vec3 offset = plane.right().scale(cell.x()).add(plane.up().scale(cell.y()));
        for (int i = 0; i < 4; i++) SHARDS.add(new Shard(plane, offset, yaw, pitch, seed(cell), i));
    }

    private static int seed(BarrierPlane.Cell cell) {
        return (cell.index() * 97 + 41) & 255;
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
            if (!active) {
                LAST_INTEGRITY.remove(id);
                LAST_HOLES.remove(id);
                CRACK_TIME.remove(id);
                Face old = LAST_FACE.remove(id);
                if (old != null) FRACTURES.remove(old.owner());
            }
            return !active;
        });
        pulsePhase = (pulsePhase + dt * 1.8f) % ((float)(Math.PI * 2));

        final float dtForFrame = dt;
        SHARDS.removeIf(h -> (h.age += dtForFrame) >= h.life);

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

    private static void renderDetachedHexes(PoseStack poseStack, VertexConsumer consumer, Vec3 camPos) {
        for (Shard h : SHARDS) {
            float t = h.age, fraction = t / h.life;
            float fade = 1 - (float)SpellContours.smooth((fraction - .38) / .62);
            if (fade < .02) continue;
            Vec3 pos = h.origin.add(h.velocity.scale(t)).add(0, -3.75 * t * t, 0).subtract(camPos);
            poseStack.pushPose();
            poseStack.translate(pos.x, pos.y, pos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(h.yaw + h.spin * t * .57f));
            poseStack.mulPose(Axis.XP.rotationDegrees(h.pitch + h.spin * t));
            poseStack.mulPose(Axis.ZP.rotationDegrees((h.piece - 1.5f) * 102 * t));
            float scale = .58f + .42f * fade;
            drawHexCell(poseStack.last().pose(), consumer, 0, 0, 0, BarrierPlane.RADIUS * scale,
                    BarrierPlane.HEIGHT * scale, (int)(149 + 100 * Math.exp(-12*t)),
                    h.piece * 32 + 16, h.seed, (int)(245 * fade));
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
        LAST_FACE.put(player.getId(), new Face(player.getUUID(), plane, yaw, pitch));
        int opened = OPENED.computeIfAbsent(player.getId(), id -> player.tickCount);
        float age = player.tickCount - opened + partialTick;
        Long holes = LAST_HOLES.put(player.getId(), plane.broken());
        Float previous = LAST_INTEGRITY.put(player.getId(), integrity);
        float[] firstCrack = CRACK_TIME.computeIfAbsent(player.getId(), id -> new float[BarrierPlane.CELLS.size()]);
        long fractures = FRACTURES.getOrDefault(player.getUUID(), 0L);
        for (var cell : BarrierPlane.CELLS) {
            float cx = cell.x(), cy = cell.y();
            float presence = plane.presence(cell);
            if (previous != null && holes != null && (holes & cell.bit()) == 0
                    && cell.presence(previous) > .08f && presence <= .08f) {
                shatter(plane, cell, yaw, pitch);
            }
            if (presence <= .08f) continue;
            float wave = Math.max(0, 1 - Math.abs(age - (float)Math.hypot(cx, cy) * 1.5f - 1) / 2);
            wave = Math.max(wave, SpellEffectRenderer.barrierPulse(
                    plane.center().add(plane.right().scale(cx)).add(plane.up().scale(cy)), partialTick));
            int alpha = Math.min(255, (int)((223 + 14 * Mth.sin(pulsePhase + cy) + 32 * wave) * presence));
            boolean stressed = (fractures & cell.bit()) != 0;
            boolean nearby = false;
            if (plane.broken() != 0) {
                for (var other : BarrierPlane.CELLS) {
                    if ((plane.broken() & other.bit()) != 0 && Math.hypot(cx - other.x(), cy - other.y()) < .57) {
                        nearby = true;
                        break;
                    }
                }
            }
            float damage = Math.max(1 - presence, stressed ? .95f : nearby ? .47f : 0f);
            int index = cell.index();
            if (damage == 0) firstCrack[index] = 0;
            else if (firstCrack[index] == 0) firstCrack[index] = player.tickCount + partialTick;
            float growth = Mth.clamp((player.tickCount + partialTick - firstCrack[index]) / 4f, 0, 1);
            drawHexCell(poseStack.last().pose(), consumer, cx, cy, 0, BarrierPlane.RADIUS, BarrierPlane.HEIGHT,
                    (int)(147 + wave * 105), 255 - Math.round(127 * damage * growth), seed(cell), alpha);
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
