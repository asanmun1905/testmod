package com.frieren.magic.client.aondor;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.ModConfig;
import com.frieren.magic.aondor.AonPlane;
import com.frieren.magic.aondor.AonStroke;
import com.frieren.magic.client.renderer.SpellEffectRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Renderizador 3D en el mundo para los trazos luminosos de AonDor anclados al plano activo,
 * con soporte para geometría de depuración (plano y ejes U/V/Normal).
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class AonStrokeRenderer {

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (AonDrawSession.isActive()) {
            Vec3 camPos = event.getCamera().getPosition();
            AonDrawSession.updateCameraMatrices(event.getModelViewMatrix(), event.getProjectionMatrix(), camPos);
        }

        AonClientDrafts.cleanupExpiredFizzles();
        if (!AonDrawSession.hasAnyRenderable() && !AonClientDrafts.hasAnyRenderable()) {
            return;
        }

        Vec3 camPos = event.getCamera().getPosition();
        Minecraft mc = Minecraft.getInstance();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        if (AonDrawSession.isActive()) {
            AonPlane plane = AonDrawSession.getPlane();
            if (ModConfig.AONDOR_DEBUG_PLANE.get()) {
                VertexConsumer dbg = bufferSource.getBuffer(SpellEffectRenderer.getFlatDebugType());
                poseStack.pushPose();
                poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                renderDebugPlane(dbg, poseStack.last().pose(), plane, camPos);
                poseStack.popPose();
                bufferSource.endBatch(SpellEffectRenderer.getFlatDebugType());
            }
            if (AonDrawSession.isEasyMode() || AonDrawSession.isDebugMode()) {
                var tpl = com.frieren.magic.aondor.AonTemplateRegistry.get(AonDrawSession.getGhostGuideId());
                if (tpl != null) {
                    VertexConsumer ghost = bufferSource.getBuffer(SpellEffectRenderer.getFlatDebugType());
                    poseStack.pushPose();
                    poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
                    renderGhostGuide(ghost, poseStack.last().pose(), plane, tpl, camPos);
                    poseStack.popPose();
                    bufferSource.endBatch(SpellEffectRenderer.getFlatDebugType());
                }
            }
        }

        if (AonDrawSession.hasStrokes() || AonClientDrafts.hasAnyRenderable()) {
            VertexConsumer consumer = bufferSource.getBuffer(SpellEffectRenderer.getWhiteAdditiveType());
            poseStack.pushPose();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f mat = poseStack.last().pose();

            if (AonDrawSession.hasStrokes()) {
                AonPlane plane = AonDrawSession.getPlane();
                for (AonStroke stroke : AonDrawSession.getStrokes()) {
                    renderStroke(consumer, mat, plane, stroke, camPos, 1.0f, 1.0f);
                }
                if (AonDrawSession.getActiveStroke() != null) {
                    renderStroke(consumer, mat, plane, AonDrawSession.getActiveStroke(), camPos, 1.0f, 1.0f);
                }
            }

            long nowMs = System.currentTimeMillis();
            for (var draft : AonClientDrafts.getDrafts()) {
                float widthMul = 1.0f;
                float alphaMul = 1.0f;
                if (draft.fizzling) {
                    float t = Math.min(1.0f, (nowMs - draft.fizzleStartMs) / (float) AonClientDrafts.FIZZLE_DURATION_MS);
                    if (t < 0.25f) {
                        // Destello inicial breve antes de apagarse
                        float flash = t / 0.25f;
                        widthMul = 1.0f + 0.55f * (float) Math.sin(flash * Math.PI);
                        alphaMul = 1.0f;
                    } else {
                        float fade = 1.0f - (t - 0.25f) / 0.75f;
                        widthMul = Math.max(0.08f, fade);
                        alphaMul = Math.max(0.0f, fade * fade);
                    }
                }
                for (AonStroke stroke : draft.strokes) {
                    renderStroke(consumer, mat, draft.plane, stroke, camPos, widthMul, alphaMul);
                }
            }

            poseStack.popPose();
            bufferSource.endBatch(SpellEffectRenderer.getWhiteAdditiveType());
        }
    }

    private static void renderStroke(VertexConsumer consumer, Matrix4f mat, AonPlane plane,
                                     AonStroke stroke, Vec3 camPos, float widthMul, float alphaMul) {
        if (alphaMul <= 0.01f) return;
        List<AonStroke.Pt> pts = stroke.getPoints();
        int n = pts.size();
        if (n < 2) return;

        Vec3[] worldPts = new Vec3[n];
        float[] wOuter = new float[n];
        float[] wCore = new float[n];
        int[] ro = new int[n], go = new int[n], bo = new int[n], ao = new int[n];
        int[] rc = new int[n], gc = new int[n], bc = new int[n], ac = new int[n];

        float baseW = stroke.getHalfWidth() * widthMul;
        int oR = Math.round(255 * alphaMul), oG = Math.round(215 * alphaMul), oB = Math.round(110 * alphaMul);
        int cR = Math.round(255 * alphaMul), cG = Math.round(252 * alphaMul), cB = Math.round(240 * alphaMul);
        int oA = Math.round(215 * alphaMul), cA = Math.round(255 * alphaMul);
        for (int i = 0; i < n; i++) {
            AonStroke.Pt p = pts.get(i);
            worldPts[i] = plane.toWorld(p.u(), p.v());
            float endTaper = (i == 0 || i == n - 1) ? 0.55f : 1.0f;
            wOuter[i] = baseW * 1.65f * endTaper;
            wCore[i] = baseW * 0.72f * endTaper;
            ro[i] = oR; go[i] = oG; bo[i] = oB; ao[i] = oA;
            rc[i] = cR; gc[i] = cG; bc[i] = cB; ac[i] = cA;
        }

        SpellEffectRenderer.drawContinuousRibbon(consumer, mat, worldPts, wOuter, ro, go, bo, ao, camPos, true, 0.25f, 0.35f);
        SpellEffectRenderer.drawContinuousRibbon(consumer, mat, worldPts, wCore, rc, gc, bc, ac, camPos, true, 0.25f, 0.35f);
    }

    private static void renderGhostGuide(VertexConsumer consumer, Matrix4f mat, AonPlane plane,
                                         com.frieren.magic.aondor.AonTemplate tpl, Vec3 camPos) {
        float scale = 0.72f;
        for (var poly : tpl.strokes()) {
            int n = poly.size();
            if (n < 2) continue;
            Vec3[] pts = new Vec3[n];
            float[] w = new float[n];
            int[] rr = new int[n], gg = new int[n], bb = new int[n], aa = new int[n];
            for (int i = 0; i < n; i++) {
                pts[i] = plane.toWorld(poly.get(i).u() * scale, poly.get(i).v() * scale);
                w[i] = 0.0045f;
                rr[i] = 150; gg[i] = 235; bb[i] = 255; aa[i] = 205;
            }
            SpellEffectRenderer.drawContinuousRibbon(consumer, mat, pts, w, rr, gg, bb, aa, camPos, true, 0.0f, 0.0f);
        }
        // Línea del Abismo fantasma abajo a la derecha
        Vec3[] ch = new Vec3[]{
                plane.toWorld(tpl.chasmU0() * scale, tpl.chasmV0() * scale),
                plane.toWorld(tpl.chasmU1() * scale, tpl.chasmV1() * scale)
        };
        float[] cw = new float[]{0.0065f, 0.0065f};
        int[] cr = new int[]{255, 255}, cg = new int[]{225, 225}, cb = new int[]{110, 110}, ca = new int[]{220, 220};
        SpellEffectRenderer.drawContinuousRibbon(consumer, mat, ch, cw, cr, cg, cb, ca, camPos, true, 0.0f, 0.0f);
    }

    private static void renderDebugPlane(VertexConsumer consumer, Matrix4f mat, AonPlane plane, Vec3 camPos) {
        float ext = plane.maxHalfExtent();
        Vec3 c00 = plane.toWorld(-ext, -ext);
        Vec3 c10 = plane.toWorld(ext, -ext);
        Vec3 c11 = plane.toWorld(ext, ext);
        Vec3 c01 = plane.toWorld(-ext, ext);

        // Borde del plano en cian
        drawDebugSeg(consumer, mat, c00, c10, camPos, 80, 220, 255);
        drawDebugSeg(consumer, mat, c10, c11, camPos, 80, 220, 255);
        drawDebugSeg(consumer, mat, c11, c01, camPos, 80, 220, 255);
        drawDebugSeg(consumer, mat, c01, c00, camPos, 80, 220, 255);

        // Ejes locales: +U (rojo), +V (verde), +Normal (azul)
        drawDebugSeg(consumer, mat, plane.origin(), plane.origin().add(plane.uAxis().scale(0.65)), camPos, 255, 70, 70);
        drawDebugSeg(consumer, mat, plane.origin(), plane.origin().add(plane.vAxis().scale(0.65)), camPos, 70, 255, 70);
        drawDebugSeg(consumer, mat, plane.origin(), plane.origin().add(plane.normal().scale(0.65)), camPos, 70, 140, 255);
    }

    private static void drawDebugSeg(VertexConsumer consumer, Matrix4f mat, Vec3 a, Vec3 b, Vec3 camPos,
                                     int r, int g, int bl) {
        Vec3[] pts = new Vec3[]{a, b};
        float[] w = new float[]{0.014f, 0.014f};
        int[] rr = new int[]{r, r}, gg = new int[]{g, g}, bb = new int[]{bl, bl}, aa = new int[]{230, 230};
        SpellEffectRenderer.drawContinuousRibbon(consumer, mat, pts, w, rr, gg, bb, aa, camPos, true, 0.0f, 0.0f);
    }
}
