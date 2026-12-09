package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.entity.VollzanbelProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/**
 * Custom 3D Hellfire renderer for {@link VollzanbelProjectileEntity}.
 * Renders a blazing white-gold inferno core surrounded by a crimson/orange magma vortex,
 * helical flame ribbons, and trailing heat-wave rings.
 */
@OnlyIn(Dist.CLIENT)
public class VollzanbelRenderer extends EntityRenderer<VollzanbelProjectileEntity> {

    private static final ResourceLocation FLAME_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/zoltraak_beam.png");

    private static final RenderType EMISSIVE_FIRE_TYPE =
            RenderType.entityTranslucentEmissive(FLAME_TEXTURE, false);

    private static final RenderType ADDITIVE_FIRE_TYPE =
            RenderType.eyes(FLAME_TEXTURE);

    private static final int RADIAL_SEGMENTS = 14;
    private static final float CORE_RADIUS = 0.24f;
    private static final float OUTER_FLAME_RADIUS = 0.46f;
    private static final float TAIL_LENGTH = 2.8f;

    public VollzanbelRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    protected int getBlockLightLevel(VollzanbelProjectileEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected int getSkyLightLevel(VollzanbelProjectileEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public boolean shouldRender(VollzanbelProjectileEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (!entity.shouldRender(camX, camY, camZ)) {
            return false;
        }
        if (entity.noCulling) {
            return true;
        }
        AABB expanded = entity.getBoundingBoxForCulling().inflate(TAIL_LENGTH + 1.0);
        return camera.isVisible(expanded);
    }

    @Override
    public void render(
            VollzanbelProjectileEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        poseStack.pushPose();

        Vec3 motion = entity.getDeltaMovement();
        float yawDeg;
        float pitchDeg;
        double speed = motion.length();
        if (speed > 1.0E-5) {
            double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
            yawDeg = (float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG);
            pitchDeg = (float) (Mth.atan2(motion.y, horizontal) * Mth.RAD_TO_DEG);
        } else {
            yawDeg = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
            pitchDeg = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        }

        poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitchDeg));

        float age = entity.tickCount + partialTick;
        float pulse = 0.9f + 0.14f * Mth.sin(age * 1.3f);
        float spin = age * 0.45f;
        float uvScroll = -age * 0.5f;

        PoseStack.Pose pose = poseStack.last();

        // 1. Emissive translucent pass: white-gold core + fiery crimson outer sheath + trailing rings
        VertexConsumer emissive = bufferSource.getBuffer(EMISSIVE_FIRE_TYPE);
        renderInfernoSphere(emissive, pose, CORE_RADIUS * pulse, 255, 245, 190, 255);
        renderInfernoSphere(emissive, pose, OUTER_FLAME_RADIUS * pulse, 255, 95, 20, 150);
        renderFlameCone(emissive, pose, TAIL_LENGTH, OUTER_FLAME_RADIUS * pulse, uvScroll, 255, 80, 15, 165);
        renderFlameRings(emissive, pose, age);

        // 2. Additive glow pass: blazing bloom + 3 swirling helical fire ribbons
        VertexConsumer additive = bufferSource.getBuffer(ADDITIVE_FIRE_TYPE);
        renderInfernoSphere(additive, pose, OUTER_FLAME_RADIUS * 1.25f * pulse, 255, 120, 25, 140);
        renderFlameCone(additive, pose, TAIL_LENGTH * 0.85f, CORE_RADIUS * 1.4f * pulse, uvScroll, 255, 190, 70, 190);
        renderHelicalFireRibbons(additive, pose, spin, age);

        // 3. Custom GLSL Hellfire shader pass for smooth turbulent flames
        VertexConsumer shaderConsumer = bufferSource.getBuffer(com.frieren.magic.client.FrierenShaders.getVollzanbelHellfireRenderType());
        Matrix4f mat = pose.pose();
        float hw = OUTER_FLAME_RADIUS * 1.8f * pulse;
        for (int p = 0; p < 2; p++) {
            float dx = (p == 0) ? hw : 0.0f;
            float dy = (p == 1) ? hw : 0.0f;
            shaderConsumer.addVertex(mat, -dx, -dy, -TAIL_LENGTH).setColor(255, 120, 30, 220).setUv(0.0f, 0.0f);
            shaderConsumer.addVertex(mat, dx, dy, -TAIL_LENGTH).setColor(255, 120, 30, 220).setUv(0.0f, 1.0f);
            shaderConsumer.addVertex(mat, dx, dy, 0.45f).setColor(255, 200, 90, 255).setUv(1.0f, 1.0f);
            shaderConsumer.addVertex(mat, -dx, -dy, 0.45f).setColor(255, 200, 90, 255).setUv(1.0f, 0.0f);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void renderInfernoSphere(VertexConsumer consumer, PoseStack.Pose pose, float radius,
                                     int r, int g, int b, int a) {
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int rings = 8;
        int sectors = 12;

        for (int i = 0; i < rings; i++) {
            float phi0 = (float) Math.PI * i / rings;
            float phi1 = (float) Math.PI * (i + 1) / rings;
            float y0 = Mth.cos(phi0) * radius;
            float y1 = Mth.cos(phi1) * radius;
            float r0 = Mth.sin(phi0) * radius;
            float r1 = Mth.sin(phi1) * radius;

            for (int j = 0; j < sectors; j++) {
                float theta0 = (float) (2.0 * Math.PI * j / sectors);
                float theta1 = (float) (2.0 * Math.PI * (j + 1) / sectors);

                float x00 = Mth.cos(theta0) * r0;
                float z00 = Mth.sin(theta0) * r0;
                float x10 = Mth.cos(theta1) * r0;
                float z10 = Mth.sin(theta1) * r0;
                float x01 = Mth.cos(theta0) * r1;
                float z01 = Mth.sin(theta0) * r1;
                float x11 = Mth.cos(theta1) * r1;
                float z11 = Mth.sin(theta1) * r1;

                addQuad(consumer, mat,
                        x00, y0, z00, 0.0f, 0.0f,
                        x10, y0, z10, 1.0f, 0.0f,
                        x11, y1, z11, 1.0f, 1.0f,
                        x01, y1, z01, 0.0f, 1.0f,
                        r, g, b, a, light);
            }
        }
    }

    private void renderFlameCone(VertexConsumer consumer, PoseStack.Pose pose, float length, float headRadius,
                                 float uvScroll, int r, int g, int b, int a) {
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int slices = 10;

        for (int s = 0; s < slices; s++) {
            float t0 = (float) s / slices;
            float t1 = (float) (s + 1) / slices;
            float z0 = -t0 * length;
            float z1 = -t1 * length;
            float rad0 = headRadius * (1.0f - t0 * 0.9f);
            float rad1 = headRadius * (1.0f - t1 * 0.9f);
            int a0 = (int) (a * (1.0f - t0 * 0.85f));
            int a1 = (int) (a * (1.0f - t1 * 0.85f));

            float v0 = t0 + uvScroll;
            float v1 = t1 + uvScroll;

            for (int i = 0; i < RADIAL_SEGMENTS; i++) {
                float ang0 = (float) (2.0 * Math.PI * i / RADIAL_SEGMENTS);
                float ang1 = (float) (2.0 * Math.PI * (i + 1) / RADIAL_SEGMENTS);
                float cos0 = Mth.cos(ang0), sin0 = Mth.sin(ang0);
                float cos1 = Mth.cos(ang1), sin1 = Mth.sin(ang1);

                float u0 = (float) i / RADIAL_SEGMENTS;
                float u1 = (float) (i + 1) / RADIAL_SEGMENTS;

                consumer.addVertex(mat, cos0 * rad0, sin0 * rad0, z0).setColor(r, g, b, a0).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(cos0, sin0, 0);
                consumer.addVertex(mat, cos1 * rad0, sin1 * rad0, z0).setColor(r, g, b, a0).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(cos1, sin1, 0);
                consumer.addVertex(mat, cos1 * rad1, sin1 * rad1, z1).setColor(r, g, b, a1).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(cos1, sin1, 0);
                consumer.addVertex(mat, cos0 * rad1, sin0 * rad1, z1).setColor(r, g, b, a1).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(cos0, sin0, 0);
            }
        }
    }

    private void renderHelicalFireRibbons(VertexConsumer consumer, PoseStack.Pose pose, float spin, float age) {
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int ribbonCount = 3;
        int steps = 16;

        for (int rib = 0; rib < ribbonCount; rib++) {
            float baseAngle = spin + (float) (2.0 * Math.PI * rib / ribbonCount);
            for (int i = 0; i < steps; i++) {
                float t0 = (float) i / steps;
                float t1 = (float) (i + 1) / steps;
                float z0 = 0.2f - t0 * TAIL_LENGTH;
                float z1 = 0.2f - t1 * TAIL_LENGTH;

                float r0 = (0.32f + 0.14f * Mth.sin(t0 * 6.0f + age * 0.4f)) * (1.0f - t0 * 0.65f);
                float r1 = (0.32f + 0.14f * Mth.sin(t1 * 6.0f + age * 0.4f)) * (1.0f - t1 * 0.65f);
                float a0 = baseAngle + t0 * 8.5f;
                float a1 = baseAngle + t1 * 8.5f;

                float x0 = Mth.cos(a0) * r0, y0 = Mth.sin(a0) * r0;
                float x1 = Mth.cos(a1) * r1, y1 = Mth.sin(a1) * r1;
                float w = 0.065f * (1.0f - t0 * 0.7f);

                int alpha0 = (int) (210 * (1.0f - t0));
                int alpha1 = (int) (210 * (1.0f - t1));

                addQuad(consumer, mat,
                        x0 - w, y0, z0, 0, 0,
                        x0 + w, y0, z0, 1, 0,
                        x1 + w, y1, z1, 1, 1,
                        x1 - w, y1, z1, 0, 1,
                        255, 140, 30, (alpha0 + alpha1) / 2, light);
                addQuad(consumer, mat,
                        x0, y0 - w, z0, 0, 0,
                        x0, y0 + w, z0, 1, 0,
                        x1, y1 + w, z1, 1, 1,
                        x1, y1 - w, z1, 0, 1,
                        255, 220, 100, (alpha0 + alpha1) / 2, light);
            }
        }
    }

    private void renderFlameRings(VertexConsumer consumer, PoseStack.Pose pose, float age) {
        Matrix4f mat = pose.pose();
        int light = LightTexture.FULL_BRIGHT;
        int ringCount = 3;

        for (int rIdx = 0; rIdx < ringCount; rIdx++) {
            float phase = ((age * 0.12f) + (float) rIdx / ringCount) % 1.0f;
            float z = 0.1f - phase * (TAIL_LENGTH * 0.85f);
            float innerR = 0.25f + phase * 0.35f;
            float outerR = innerR + 0.08f;
            int alpha = (int) (180 * (1.0f - phase));

            for (int i = 0; i < RADIAL_SEGMENTS; i++) {
                float a0 = (float) (2.0 * Math.PI * i / RADIAL_SEGMENTS);
                float a1 = (float) (2.0 * Math.PI * (i + 1) / RADIAL_SEGMENTS);
                float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
                float c1 = Mth.cos(a1), s1 = Mth.sin(a1);

                addQuad(consumer, mat,
                        c0 * innerR, s0 * innerR, z, 0, 0,
                        c0 * outerR, s0 * outerR, z, 1, 0,
                        c1 * outerR, s1 * outerR, z, 1, 1,
                        c1 * innerR, s1 * innerR, z, 0, 1,
                        255, 110, 20, alpha, light);
            }
        }
    }

    private static void addQuad(VertexConsumer consumer, Matrix4f mat,
                                float x0, float y0, float z0, float u0, float v0,
                                float x1, float y1, float z1, float u1, float v1,
                                float x2, float y2, float z2, float u2, float v2,
                                float x3, float y3, float z3, float u3, float v3,
                                int r, int g, int b, int a, int light) {
        consumer.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        consumer.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(VollzanbelProjectileEntity entity) {
        return FLAME_TEXTURE;
    }
}
