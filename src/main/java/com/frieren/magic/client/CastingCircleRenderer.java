package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.item.StaffItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class CastingCircleRenderer {

    private static final ResourceLocation ZOLTRAAK_CIRCLE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/zoltraak_circle.png");

    private static final ResourceLocation VOLLZANBEL_CIRCLE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, "textures/misc/vollzanbel_circle.png");

    private static final RenderType MAGIC_CIRCLE_RENDER_TYPE =
            RenderType.entityTranslucentCull(ZOLTRAAK_CIRCLE_TEXTURE);

    private static final RenderType MAGIC_CIRCLE_BLOOM_TYPE =
            RenderType.eyes(ZOLTRAAK_CIRCLE_TEXTURE);

    private static final RenderType VOLLZANBEL_CIRCLE_RENDER_TYPE =
            RenderType.entityTranslucentCull(VOLLZANBEL_CIRCLE_TEXTURE);

    private static final RenderType VOLLZANBEL_CIRCLE_BLOOM_TYPE =
            RenderType.eyes(VOLLZANBEL_CIRCLE_TEXTURE);

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        renderCirclePass(mc, camPos, poseStack, bufferSource.getBuffer(MAGIC_CIRCLE_RENDER_TYPE), partialTick, false);
        bufferSource.endBatch(MAGIC_CIRCLE_RENDER_TYPE);

        renderCirclePass(mc, camPos, poseStack, bufferSource.getBuffer(MAGIC_CIRCLE_BLOOM_TYPE), partialTick, true);
        bufferSource.endBatch(MAGIC_CIRCLE_BLOOM_TYPE);

        renderVollzanbelCirclePass(mc, camPos, poseStack, bufferSource.getBuffer(VOLLZANBEL_CIRCLE_RENDER_TYPE), partialTick, false);
        bufferSource.endBatch(VOLLZANBEL_CIRCLE_RENDER_TYPE);

        renderVollzanbelCirclePass(mc, camPos, poseStack, bufferSource.getBuffer(VOLLZANBEL_CIRCLE_BLOOM_TYPE), partialTick, true);
        bufferSource.endBatch(VOLLZANBEL_CIRCLE_BLOOM_TYPE);
    }

    private static void renderVollzanbelCirclePass(Minecraft mc, Vec3 camPos, PoseStack poseStack,
                                                   VertexConsumer consumer, float partialTick, boolean bloom) {
        for (var entry : com.frieren.magic.client.renderer.SpellEffectRenderer.collectActiveCasters(mc.level)) {
            if (!"vollzanbel".equals(entry.spellId())) continue;
            var caster = entry.entity();
            int useTicks = caster.tickCount;
            float age = useTicks + partialTick;
            float diameter = com.frieren.magic.ModConfig.VOLLZANBEL_CIRCLE_DIAMETER.get().floatValue();
            float pulse = 0.96f + 0.04f * Mth.sin(age * 0.28f);
            float radius = (diameter * 0.5f) * pulse * (bloom ? 1.02f : 1.0f);

            double eyeX = Mth.lerp(partialTick, caster.xOld, caster.getX());
            double eyeY = Mth.lerp(partialTick, caster.yOld, caster.getY()) + caster.getEyeHeight();
            double eyeZ = Mth.lerp(partialTick, caster.zOld, caster.getZ());

            float yaw = caster.getViewYRot(partialTick);
            float pitch = caster.getViewXRot(partialTick);
            Vec3 look = caster.getViewVector(partialTick).normalize();
            Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 right = look.cross(worldUp).normalize();
            Vec3 up = right.cross(look).normalize();
            double handSign = (caster.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;

            double dist = 1.65;
            double offX = handSign * 0.34;
            double offY = -0.14;
            double bx = eyeX + (look.x * dist) + right.x * offX + up.x * offY - camPos.x;
            double by = eyeY + (look.y * dist) + right.y * offX + up.y * offY - camPos.y;
            double bz = eyeZ + (look.z * dist) + right.z * offX + up.z * offY - camPos.z;

            poseStack.pushPose();
            poseStack.translate(bx, by, bz);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw + 180.0f));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(age * 0.85f));

            Matrix4f mat = poseStack.last().pose();
            drawCircleQuad(mat, consumer, radius, bloom ? 120 : 235);

            poseStack.popPose();
        }
    }

    private static void drawCenterFireSphere(Matrix4f mat, VertexConsumer consumer, float r, boolean bloom) {
        int rings = 6;
        int sectors = 8;
        int light = 0xF000F0;
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        int red = 255;
        int green = bloom ? 215 : 55;
        int blue = bloom ? 220 : 65;
        int alpha = bloom ? 190 : 240;

        for (int i = 0; i < rings; i++) {
            float phi0 = (float) Math.PI * i / rings;
            float phi1 = (float) Math.PI * (i + 1) / rings;
            float y0 = Mth.cos(phi0) * r;
            float y1 = Mth.cos(phi1) * r;
            float r0 = Mth.sin(phi0) * r;
            float r1 = Mth.sin(phi1) * r;
            for (int j = 0; j < sectors; j++) {
                float t0 = (float) (2.0 * Math.PI * j / sectors);
                float t1 = (float) (2.0 * Math.PI * (j + 1) / sectors);
                float x00 = Mth.cos(t0) * r0, z00 = Mth.sin(t0) * r0;
                float x10 = Mth.cos(t1) * r0, z10 = Mth.sin(t1) * r0;
                float x01 = Mth.cos(t0) * r1, z01 = Mth.sin(t0) * r1;
                float x11 = Mth.cos(t1) * r1, z11 = Mth.sin(t1) * r1;
                consumer.addVertex(mat, x00, y0, z00).setColor(red, green, blue, alpha).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light).setNormal(0, 1, 0);
                consumer.addVertex(mat, x10, y0, z10).setColor(red, green, blue, alpha).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light).setNormal(0, 1, 0);
                consumer.addVertex(mat, x11, y1, z11).setColor(red, green, blue, alpha).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light).setNormal(0, 1, 0);
                consumer.addVertex(mat, x01, y1, z01).setColor(red, green, blue, alpha).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light).setNormal(0, 1, 0);
            }
        }
    }

    // Keep the glyph just behind the opaque beam cap, with its rim outside the bell.
    private static float largeRadius() {
        return com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_BELL_RADIUS.get().floatValue() * 1.18f;
    }

    private static void renderCirclePass(Minecraft mc, Vec3 camPos, PoseStack poseStack,
                                         VertexConsumer consumer, float partialTick, boolean bloom) {
        for (Player player : mc.level.players()) {
            if (player.isUsingItem() && player.getUseItem().getItem() instanceof StaffItem staff) {
                // El círculo mágico canónico solo pertenece a Zoltraak (todas sus variantes)
                String sustained = com.frieren.magic.client.renderer.SpellEffectRenderer.getSustainedSpell(player.getUUID());
                String activeSpell = sustained == null && player == mc.player
                        ? ClientWizardData.getSelectedSpell() : sustained;
                if (activeSpell != null && activeSpell.startsWith("zoltraak")) {
                    int useTicks = player.getTicksUsingItem();
                    float castSpeed = staff.getCastSpeedModifier();
                    float age = useTicks + partialTick;

                    // Comprobar qué variante está activa (single, rapid, large)
                    String variant = "single";
                    if (activeSpell.contains("rapid")) variant = "rapid";
                    else if (activeSpell.contains("large")) variant = "large";

                    if ("rapid".equals(variant)) {
                        // Rapid: solo se renderizan los círculos frontales que aparecen al disparar (ver abajo)
                    } else if ("large".equals(variant)) {
                        // Large: círculo mágico vertical blanco (~3.5 bloques de diámetro) a 2.5 bloques delante
                        Vec3 eyePos = player.getEyePosition(partialTick);
                        Vec3 look = player.getViewVector(partialTick).normalize();
                        Vec3 pos = eyePos.add(look.scale(2.44));
                        float effectiveTicks = (useTicks + partialTick) * castSpeed;
                        float grow = Math.min(1.0f, effectiveTicks / 12.0f);
                        float radius = (largeRadius() * (0.75f + grow * 0.25f)) * (bloom ? 1.03f : 1.0f);

                        poseStack.pushPose();
                        poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
                        poseStack.mulPose(new org.joml.Quaternionf().rotateTo(0f, 0f, 1f, (float) look.x, (float) look.y, (float) look.z));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 1.4f));
                        drawCircleQuad(poseStack.last().pose(), consumer, radius, bloom ? 165 : 240);
                        poseStack.popPose();
                    } else {
                        // Single: un único círculo mágico blanco (~1.2 bloques de diámetro) delante del báculo
                        Vec3 eyePos = player.getEyePosition(partialTick);
                        Vec3 look = player.getViewVector(partialTick).normalize();
                        Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                        Vec3 right = look.cross(worldUp).normalize();
                        Vec3 up = right.cross(look).normalize();
                        double handSign = (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
                        Vec3 pos = eyePos.add(look.scale(1.45)).add(right.scale(handSign * 0.28)).add(up.scale(-0.14));
                        float effectiveTicks = (useTicks + partialTick) * castSpeed;
                        float grow = Math.min(1.0f, effectiveTicks / 12.0f);
                        float radius = (0.45f + grow * 0.15f) * (bloom ? 1.03f : 1.0f);

                        poseStack.pushPose();
                        poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
                        poseStack.mulPose(new org.joml.Quaternionf().rotateTo(0f, 0f, 1f, (float) look.x, (float) look.y, (float) look.z));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(-age * 2.1f));
                        drawCircleQuad(poseStack.last().pose(), consumer, radius, bloom ? 155 : 235);
                        poseStack.popPose();
                    }
                }
            }
        }

        // Círculos mágicos de Zoltraak para mobs de demostración
        for (var e : mc.level.entitiesForRendering()) {
            if (e instanceof com.frieren.magic.entity.SpellCasterDummyEntity dummy && dummy.isAlive()) {
                String spellId = dummy.getSpellId();
                if (!spellId.startsWith("zoltraak") || "zoltraak_rapid".equals(spellId)) continue;
                float age = dummy.tickCount + partialTick;
                Vec3 eyePos = dummy.getEyePosition(partialTick);
                Vec3 look = dummy.getViewVector(partialTick).normalize();
                if ("zoltraak_large".equals(spellId)) {
                    Vec3 pos = eyePos.add(look.scale(2.44));
                    float radius = largeRadius() * (bloom ? 1.03f : 1.0f);
                    poseStack.pushPose();
                    poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
                    poseStack.mulPose(new org.joml.Quaternionf().rotateTo(0f, 0f, 1f, (float) look.x, (float) look.y, (float) look.z));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(age * 1.4f));
                    drawCircleQuad(poseStack.last().pose(), consumer, radius, bloom ? 165 : 240);
                    poseStack.popPose();
                } else {
                    Vec3 worldUp = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                    Vec3 right = look.cross(worldUp).normalize();
                    Vec3 up = right.cross(look).normalize();
                    double handSign = (dummy.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT) ? 1.0 : -1.0;
                    Vec3 pos = eyePos.add(look.scale(1.45)).add(right.scale(handSign * 0.28)).add(up.scale(-0.14));
                    float radius = 0.60f * (bloom ? 1.03f : 1.0f);
                    poseStack.pushPose();
                    poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
                    poseStack.mulPose(new org.joml.Quaternionf().rotateTo(0f, 0f, 1f, (float) look.x, (float) look.y, (float) look.z));
                    poseStack.mulPose(Axis.ZP.rotationDegrees(-age * 2.1f));
                    drawCircleQuad(poseStack.last().pose(), consumer, radius, bloom ? 155 : 235);
                    poseStack.popPose();
                }
            }
        }

        // Renderizar círculos mágicos frontales al disparar en modo Zoltraak Rapid
        for (float[] c : com.frieren.magic.client.renderer.SpellEffectRenderer.getRapidZoltraakCircles(partialTick)) {
            Vec3 pos = new Vec3(c[0], c[1], c[2]);
            Vec3 dir = new Vec3(c[3], c[4], c[5]).normalize();
            float baseRadius = c[6];
            float progress = c[7];

            float popScale = 1.0f - 0.6f * (float) Math.pow(Math.max(0, 1 - progress * 5), 3);
            float fade = 1.0f - Math.max(0.0f, (progress - 0.55f) / 0.45f);
            int alpha = (int) ((bloom ? 150 : 245) * fade);
            if (alpha <= 6) continue;

            float rotSign = ((Math.abs((int) (pos.x * 13.0 + pos.z * 7.0)) % 2) == 0) ? 1.0f : -1.0f;
            float baseSpin = (float) ((pos.x * 37.0 + pos.y * 53.0 + pos.z * 19.0) % 360.0);

            poseStack.pushPose();
            poseStack.translate(pos.x - camPos.x, pos.y - camPos.y, pos.z - camPos.z);
            poseStack.mulPose(new org.joml.Quaternionf().rotateTo(0f, 0f, 1f, (float) dir.x, (float) dir.y, (float) dir.z));
            poseStack.mulPose(Axis.ZP.rotationDegrees(baseSpin + progress * 140.0f * rotSign));

            Matrix4f mat = poseStack.last().pose();
            drawCircleQuad(mat, consumer, baseRadius * popScale * (bloom ? 1.04f : 1.0f), alpha);
            poseStack.popPose();
        }
    }

    private static void renderMagicCircleOffset(Player player, int ticks, float castSpeedModifier,
                                                 Vec3 camPos, PoseStack poseStack, VertexConsumer consumer,
                                                 float partialTick, double dist, float scaleMult, boolean bloom,
                                                 Vec3 right, Vec3 up, double offX, double offY) {
        double eyeX = Mth.lerp(partialTick, player.xOld, player.getX());
        double eyeY = Mth.lerp(partialTick, player.yOld, player.getY()) + player.getEyeHeight();
        double eyeZ = Mth.lerp(partialTick, player.zOld, player.getZ());

        float yaw = player.getViewYRot(partialTick);
        float pitch = player.getViewXRot(partialTick);

        float f = -yaw * ((float) Math.PI / 180F) - (float) Math.PI;
        float f1 = -pitch * ((float) Math.PI / 180F);
        float f2 = -Mth.cos(f1);
        float f3 = Mth.sin(f1);
        Vec3 look = new Vec3(Mth.sin(f) * f2, f3, Mth.cos(f) * f2).normalize();

        double bx = eyeX + (look.x * dist) + right.x * offX + up.x * offY - camPos.x;
        double by = eyeY + (look.y * dist) + right.y * offX + up.y * offY - camPos.y;
        double bz = eyeZ + (look.z * dist) + right.z * offX + up.z * offY - camPos.z;

        poseStack.pushPose();
        poseStack.translate(bx, by, bz);

        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw + 180.0f));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));

        float spinAngle = (ticks + partialTick) * 2.2f * -1.4f;
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinAngle));

        float effectiveTicks = (ticks + partialTick) * castSpeedModifier;
        float scaleProgress = Math.min(1.0f, effectiveTicks / 18.0f);
        float radius = (0.70f + (scaleProgress * 0.55f)) * scaleMult * (bloom ? 1.04f : 1.0f);

        Matrix4f mat = poseStack.last().pose();
        drawCircleQuad(mat, consumer, radius, bloom ? 155 : 225);

        poseStack.popPose();
    }

    private static void renderMagicCircle(Player player, int ticks, float castSpeedModifier, Vec3 camPos, PoseStack poseStack,
                                          VertexConsumer consumer, float partialTick, double dist, float scaleMult, boolean bloom) {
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

        double bx = eyeX + (look.x * dist) - camPos.x;
        double by = eyeY + (look.y * dist) - camPos.y;
        double bz = eyeZ + (look.z * dist) - camPos.z;

        poseStack.pushPose();
        poseStack.translate(bx, by, bz);

        // Orientar plano rígidamente hacia la cámara/ojos
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw + 180.0f));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));

        // Rotación continua del círculo mágico de Zoltraak
        float spinAngle = (ticks + partialTick) * 2.2f * (scaleMult < 1.0f ? -1.4f : 1.0f);
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinAngle));

        // Crecimiento suave al concentrar (escalado con la velocidad de lanzamiento del báculo)
        float effectiveTicks = (ticks + partialTick) * castSpeedModifier;
        float scaleProgress = Math.min(1.0f, effectiveTicks / 18.0f);
        float radius = (0.70f + (scaleProgress * 0.55f)) * scaleMult * (bloom ? 1.04f : 1.0f);

        Matrix4f mat = poseStack.last().pose();
        drawCircleQuad(mat, consumer, radius, bloom ? 175 : 245);

        // Si la concentración es alta (>12 ticks efectivos), dibujar segundo anillo concéntrico interior en contrarotación
        if (effectiveTicks > 12.0f) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(-spinAngle * 2.5f));
            Matrix4f innerMat = poseStack.last().pose();
            drawCircleQuad(innerMat, consumer, radius * 0.65f, bloom ? 140 : 210);
        }

        poseStack.popPose();
    }

    private static void drawCircleQuad(Matrix4f mat, VertexConsumer consumer, float r, int alpha) {
        float x0 = -r;
        float x1 = r;
        float y0 = -r;
        float y1 = r;

        int light = 0xF000F0; // FullBright (emisión de luz pura sin sombras de noche)
        int red = 255, green = 255, blue = 255;
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;

        // Frontal
        consumer.addVertex(mat, x0, y0, 0).setColor(red, green, blue, alpha).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(mat, x1, y0, 0).setColor(red, green, blue, alpha).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(mat, x1, y1, 0).setColor(red, green, blue, alpha).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);
        consumer.addVertex(mat, x0, y1, 0).setColor(red, green, blue, alpha).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, 1);

        // Trasera
        consumer.addVertex(mat, x0, y1, 0).setColor(red, green, blue, alpha).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
        consumer.addVertex(mat, x1, y1, 0).setColor(red, green, blue, alpha).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
        consumer.addVertex(mat, x1, y0, 0).setColor(red, green, blue, alpha).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
        consumer.addVertex(mat, x0, y0, 0).setColor(red, green, blue, alpha).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(0, 0, -1);
    }
}
