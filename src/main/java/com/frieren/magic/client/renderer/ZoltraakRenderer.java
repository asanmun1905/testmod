package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.client.FrierenShaders;
import com.frieren.magic.entity.ZoltraakProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Renderer orientado a cámara (billboards) para {@link ZoltraakProjectileEntity}.
 * Dibuja láseres finos con núcleo blanco puro sobreexpuesto y borde cian/azul eléctrico,
 * siguiendo el trail curvado en modo Rapid (sin aros flotantes ni cuñas cian).
 */
@OnlyIn(Dist.CLIENT)
public class ZoltraakRenderer extends EntityRenderer<ZoltraakProjectileEntity> {

    private static final ResourceLocation BEAM_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/entity/zoltraak_beam.png");

    public ZoltraakRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    protected int getBlockLightLevel(ZoltraakProjectileEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    protected int getSkyLightLevel(ZoltraakProjectileEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public boolean shouldRender(ZoltraakProjectileEntity entity, Frustum camera, double camX, double camY, double camZ) {
        if (!entity.shouldRender(camX, camY, camZ)) {
            return false;
        }
        if (entity.noCulling) {
            return true;
        }
        AABB expandedBounds = entity.getBoundingBoxForCulling().inflate(6.0);
        return camera.isVisible(expandedBounds);
    }

    @Override
    public void render(
            ZoltraakProjectileEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        boolean rapid = entity.isRapid();
        FrierenShaders.applyZoltraakBeamUniforms(rapid);

        Vec3 entityPos = entity.getPosition(partialTick);
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 camLocal = camPos.subtract(entityPos);

        Vec3 motion = entity.getDeltaMovement();
        Vec3 fwd = (motion.lengthSqr() > 1.0E-6)
                ? motion.normalize()
                : Vec3.directionFromRotation(entity.getXRot(), entity.getYRot()).normalize();

        List<Vec3> pts = new ArrayList<>();
        if (entity.clientTrail.size() >= 2) {
            // The latest sample is ahead of the interpolated head until the tick ends.
            for (int i = 0; i < entity.clientTrail.size() - 1; i++) {
                pts.add(entity.clientTrail.get(i).subtract(entityPos));
            }
            pts.add(fwd.scale(0.35));
        } else {
            float tailLen = (rapid ? 1.8f : 3.2f) * Mth.clamp(entity.tickCount + partialTick, .01f, 1f);
            pts.add(fwd.scale(-tailLen));
            pts.add(fwd.scale(0.35));
        }

        // Clip the predicted head and trail during the server's removal round trip.
        Vec3 tail = entityPos.add(pts.getFirst());
        var contact = com.frieren.magic.spell.BarrierPlane.first(entity.level(), entity.getOwner(),
                tail, entityPos.add(pts.getLast()), partialTick);
        if (contact != null) {
            Vec3 local = contact.point().subtract(entityPos);
            while (pts.size() > 1 && pts.getLast().subtract(local).dot(contact.normal()) <= 0) pts.removeLast();
            pts.add(local);
        }

        VertexConsumer consumer = bufferSource.getBuffer(FrierenShaders.getZoltraakBeamRenderType());
        Matrix4f mat = poseStack.last().pose();

        float headHalfWidth = rapid ? 0.24f : 0.41f;
        float tailHalfWidth = rapid ? 0.11f : 0.18f;
        int n = pts.size();
        for (int i = 0; i < n - 1; i++) {
            float u0 = (float) i / (n - 1);
            float u1 = (float) (i + 1) / (n - 1);
            float hw0 = Mth.lerp(u0, tailHalfWidth, headHalfWidth);
            float hw1 = Mth.lerp(u1, tailHalfWidth, headHalfWidth);
            int a0 = Mth.clamp((int) (255 * (0.25f + 0.75f * u0)), 0, 255);
            int a1 = Mth.clamp((int) (255 * (0.25f + 0.75f * u1)), 0, 255);
            drawCameraBillboardSegment(consumer, mat, pts.get(i), pts.get(i + 1), camLocal, hw0, hw1, u0, u1, a0, a1);
        }

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void drawCameraBillboardSegment(VertexConsumer consumer, Matrix4f mat,
                                                   Vec3 a, Vec3 b, Vec3 camLocal,
                                                   float hwA, float hwB,
                                                   float u0, float u1, int a0, int a1) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-6) return;
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 toCam = camLocal.subtract(mid);
        if (toCam.lengthSqr() < 1e-6) toCam = new Vec3(0, 1, 0);

        Vec3 side = dir.cross(toCam);
        if (side.lengthSqr() < 1e-6) {
            Vec3 fallbackUp = Math.abs(dir.normalize().y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            side = dir.cross(fallbackUp);
        }
        side = side.normalize();

        Vec3 s0 = a.subtract(side.scale(hwA));
        Vec3 s1 = a.add(side.scale(hwA));
        Vec3 e1 = b.add(side.scale(hwB));
        Vec3 e0 = b.subtract(side.scale(hwB));

        consumer.addVertex(mat, (float) s0.x, (float) s0.y, (float) s0.z).setColor(255, 255, 255, a0).setUv(u0, 0.0f);
        consumer.addVertex(mat, (float) s1.x, (float) s1.y, (float) s1.z).setColor(255, 255, 255, a0).setUv(u0, 1.0f);
        consumer.addVertex(mat, (float) e1.x, (float) e1.y, (float) e1.z).setColor(255, 255, 255, a1).setUv(u1, 1.0f);
        consumer.addVertex(mat, (float) e0.x, (float) e0.y, (float) e0.z).setColor(255, 255, 255, a1).setUv(u1, 0.0f);
    }

    @Override
    public ResourceLocation getTextureLocation(ZoltraakProjectileEntity entity) {
        return BEAM_TEXTURE;
    }
}
