package com.frieren.magic.client.renderer;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.client.FrierenShaders;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Multi-pass Post-Processing Bloom pipeline (13-tap downsample + 9-tap tent upsample + additive composite)
 * inspired by RimuLib / The Shooting Star. Runs only when luminous spells are active.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID, value = Dist.CLIENT)
public class FrierenBloomPipeline {

    private static TextureTarget sceneCopy;
    private static TextureTarget mip0;
    private static TextureTarget mip1;
    private static TextureTarget mip2;
    private static int cachedW = -1;
    private static int cachedH = -1;

    // Restrict the difference pass to our own draw calls. Skip alternate shader-pack targets.
    static boolean captureScene() {
        if (com.frieren.magic.ModConfig.SPELL_BLOOM.get() <= 0 || FrierenShaders.getBloomDownShader() == null
                || FrierenShaders.getBloomUpShader() == null) return false;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (main.width < 8 || main.height < 8 || org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) return false;
        ensureTargets(main.width, main.height);
        GlStateManager._glBindFramebuffer(36008, main.frameBufferId);
        GlStateManager._glBindFramebuffer(36009, sceneCopy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, 16384, 9728);
        main.bindWrite(true);
        return true;
    }

    static void compositeSpells() {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) return;
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            bloom(main, FrierenShaders.getBloomDownShader(), FrierenShaders.getBloomUpShader(),
                    new Matrix4f().setOrtho(0, 1, 0, 1, -1, 1), new Matrix4f(), true);
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            main.bindWrite(true);
        }
    }

    private static void bloom(RenderTarget main, ShaderInstance down, ShaderInstance up,
                              Matrix4f ortho, Matrix4f identity, boolean selective) {
        float intensity = selective ? com.frieren.magic.ModConfig.SPELL_BLOOM.get().floatValue() : 0.36f;
        RenderSystem.disableBlend();
        runDownsample(down, main.getColorTextureId(), main.width, main.height, mip0, selective ? 2 : 1, 0.88f, selective ? 1.6f : 0.9f, ortho, identity);
        runDownsample(down, mip0.getColorTextureId(), mip0.width, mip0.height, mip1, 0, 0, 1, ortho, identity);
        runDownsample(down, mip1.getColorTextureId(), mip1.width, mip1.height, mip2, 0, 0, 1, ortho, identity);
        runUpsample(up, mip2.getColorTextureId(), mip2.width, mip2.height, mip1, 1, ortho, identity);
        runUpsample(up, mip1.getColorTextureId(), mip1.width, mip1.height, mip0, 1, ortho, identity);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        runUpsample(up, mip0.getColorTextureId(), mip0.width, mip0.height, main, intensity, ortho, identity);
    }

    @SubscribeEvent
    public static void onAfterLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (!SpellEffectRenderer.hasAnyActiveEffects()) {
            return;
        }

        ShaderInstance downShader = FrierenShaders.getBloomDownShader();
        ShaderInstance upShader = FrierenShaders.getBloomUpShader();
        if (downShader == null || upShader == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        RenderTarget mainTarget = mc.getMainRenderTarget();
        int w = mainTarget.width;
        int h = mainTarget.height;
        if (w < 8 || h < 8) {
            return;
        }

        ensureTargets(w, h);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        try {
            Matrix4f ortho = new Matrix4f().setOrtho(0.0f, 1.0f, 0.0f, 1.0f, -1.0f, 1.0f);
            Matrix4f identity = new Matrix4f();

            // ─── BLACK HOLE POST-PROCESS (Geodesic gravitational lensing) ───
            // This runs BEFORE bloom so the warped scene feeds into the bloom chain
            net.minecraft.world.phys.Vec3 camPos = event.getCamera().getPosition();
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
            var holes = SpellEffectRenderer.getActiveBlackHoles(camPos, partialTick);
            ShaderInstance holeShader = FrierenShaders.getBlackHolePostShader();
            if (!holes.isEmpty() && holeShader != null) {
                Matrix4f viewMat = event.getModelViewMatrix();
                Matrix4f projMat = event.getProjectionMatrix();
                for (float[] holeInfo : holes) {
                    runBlackHolePostPass(holeShader, mainTarget, viewMat, projMat, holeInfo, ortho, identity);
                }
            }

            // Bloom limpio con umbral alto SOLO para las líneas luminosas de AonDor (sin lavar el cielo/pantalla)
            if (com.frieren.magic.client.aondor.AonDrawSession.hasStrokes()
                    || com.frieren.magic.client.aondor.AonClientDrafts.hasAnyRenderable()) {
                bloom(mainTarget, downShader, upShader, ortho, identity, false);
            }

            // 5. IMPACT FRAMES DE DOOM (negativo + flash blanco a ~12fps, máx 3/s)
            float impactFrac = com.frieren.magic.client.ClientAccess.getDoomImpactFrameFrac();
            ShaderInstance impactShader = FrierenShaders.getImpactFramePostShader();
            if (impactFrac >= 0.0f && impactShader != null) {
                runImpactFramePass(impactShader, mainTarget, impactFrac,
                        com.frieren.magic.ModConfig.DOOM_IMPACT_FRAME_INTENSITY.get().floatValue(), ortho, identity);
            }
        } finally {
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            mainTarget.bindWrite(true);
        }
    }

    private static void runBlackHolePostPass(ShaderInstance shader, RenderTarget mainTarget,
                                             Matrix4f viewMat, Matrix4f projMat,
                                             float[] holeInfo, Matrix4f ortho, Matrix4f identity) {
        // Copy current scene color to sceneCopy so we can sample DiffuseSampler while writing to mainTarget
        RenderSystem.disableBlend();
        GlStateManager._glBindFramebuffer(36008, mainTarget.frameBufferId); // GL_READ_FRAMEBUFFER
        GlStateManager._glBindFramebuffer(36009, sceneCopy.frameBufferId);  // GL_DRAW_FRAMEBUFFER
        GlStateManager._glBlitFrameBuffer(0, 0, mainTarget.width, mainTarget.height,
                0, 0, sceneCopy.width, sceneCopy.height, 16384, 9728); // GL_COLOR_BUFFER_BIT, GL_NEAREST

        mainTarget.bindWrite(true);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, sceneCopy.getColorTextureId());
        RenderSystem.setShaderTexture(1, mainTarget.getDepthTextureId());
        shader.setSampler("DiffuseSampler", sceneCopy.getColorTextureId());
        shader.setSampler("DepthSampler", mainTarget.getDepthTextureId());

        Matrix4f invProj = new Matrix4f(projMat).invert();
        Matrix4f invView = new Matrix4f(viewMat).invert();
        Matrix4f viewProj = new Matrix4f(projMat).mul(viewMat);

        var invProjU = shader.getUniform("InvProj");
        if (invProjU != null) invProjU.set(invProj);
        var invViewU = shader.getUniform("InvView");
        if (invViewU != null) invViewU.set(invView);
        var viewProjU = shader.getUniform("ViewProj");
        if (viewProjU != null) viewProjU.set(viewProj);
        var holePosU = shader.getUniform("HolePos");
        if (holePosU != null) holePosU.set(holeInfo[0], holeInfo[1], holeInfo[2], holeInfo[3]);

        boolean isDoom = holeInfo.length > 6 && holeInfo[6] > 0.5f;
        float nx = 0.14f, ny = 0.96f, nz = 0.24f;
        if (isDoom) {
            // Inclinación ~15° respecto a la cámara para la raja brillante cruzando el núcleo y espigas horizontales
            double len = Math.sqrt(holeInfo[0] * holeInfo[0] + holeInfo[1] * holeInfo[1] + holeInfo[2] * holeInfo[2]);
            double vx = len > 1e-4 ? holeInfo[0] / len : 0.0;
            double vy = len > 1e-4 ? holeInfo[1] / len : 0.0;
            double vz = len > 1e-4 ? holeInfo[2] / len : -1.0;
            double sin15 = Math.sin(Math.toRadians(15.0));
            double cos15 = Math.cos(Math.toRadians(15.0));
            nx = (float) (-vx * sin15);
            ny = (float) cos15;
            nz = (float) (-vz * sin15);
        }
        var holeNormalU = shader.getUniform("HoleNormal");
        if (holeNormalU != null) holeNormalU.set(nx, ny, nz, holeInfo[4]);
        var novaU = shader.getUniform("Supernova");
        if (novaU != null) novaU.set(holeInfo.length > 5 ? holeInfo[5] : 0.0f);

        var doomModeU = shader.getUniform("DoomMode");
        if (doomModeU != null) doomModeU.set(isDoom ? 1.0f : 0.0f);
        var innerU = shader.getUniform("InnerColor");
        if (innerU != null) innerU.set(1.0f, 0.953f, 0.839f); // #fff3d6
        var outerU = shader.getUniform("OuterColor");
        if (outerU != null) outerU.set(1.0f, 0.039f, 0.118f); // #ff0a1e
        var glowU = shader.getUniform("GlowIntensity");
        if (glowU != null) glowU.set(isDoom ? 1.45f : 1.0f);

        String q = com.frieren.magic.ModConfig.DOOM_QUALITY.get();
        float maxSteps = isDoom ? ("LOW".equalsIgnoreCase(q) ? 44.0f : ("MEDIUM".equalsIgnoreCase(q) ? 64.0f : 88.0f)) : 88.0f;
        var stepsU = shader.getUniform("MaxSteps");
        if (stepsU != null) stepsU.set(maxSteps);

        drawFullscreenQuad(ortho, identity);
    }

    private static void runImpactFramePass(ShaderInstance shader, RenderTarget mainTarget,
                                           float impactFrac, float intensity, Matrix4f ortho, Matrix4f identity) {
        RenderSystem.disableBlend();
        GlStateManager._glBindFramebuffer(36008, mainTarget.frameBufferId);
        GlStateManager._glBindFramebuffer(36009, sceneCopy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, mainTarget.width, mainTarget.height,
                0, 0, sceneCopy.width, sceneCopy.height, 16384, 9728);

        mainTarget.bindWrite(true);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, sceneCopy.getColorTextureId());
        shader.setSampler("DiffuseSampler", sceneCopy.getColorTextureId());
        var fracU = shader.getUniform("ImpactFrac");
        if (fracU != null) fracU.set(impactFrac);
        var intU = shader.getUniform("Intensity");
        if (intU != null) intU.set(intensity);
        drawFullscreenQuad(ortho, identity);
    }

    private static void runBeamPostPass(ShaderInstance shader, RenderTarget mainTarget,
                                        Matrix4f viewMat, Matrix4f projMat,
                                        float[] beam, Matrix4f ortho, Matrix4f identity) {
        RenderSystem.disableBlend();
        GlStateManager._glBindFramebuffer(36008, mainTarget.frameBufferId); // GL_READ_FRAMEBUFFER
        GlStateManager._glBindFramebuffer(36009, sceneCopy.frameBufferId);  // GL_DRAW_FRAMEBUFFER
        GlStateManager._glBlitFrameBuffer(0, 0, mainTarget.width, mainTarget.height,
                0, 0, sceneCopy.width, sceneCopy.height, 16384, 9728);

        mainTarget.bindWrite(true);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, sceneCopy.getColorTextureId());
        RenderSystem.setShaderTexture(1, mainTarget.getDepthTextureId());
        shader.setSampler("DiffuseSampler", sceneCopy.getColorTextureId());
        shader.setSampler("DepthSampler", mainTarget.getDepthTextureId());

        Matrix4f invProj = new Matrix4f(projMat).invert();
        Matrix4f invView = new Matrix4f(viewMat).invert();

        var invProjU = shader.getUniform("InvProj");
        if (invProjU != null) invProjU.set(invProj);
        var invViewU = shader.getUniform("InvView");
        if (invViewU != null) invViewU.set(invView);
        var startU = shader.getUniform("StartPos");
        if (startU != null) startU.set(beam[1], beam[2], beam[3], 1.0f);
        var endU = shader.getUniform("EndPos");
        if (endU != null) endU.set(beam[4], beam[5], beam[6], 1.0f);
        var paramsU = shader.getUniform("BeamParams");
        if (paramsU != null) paramsU.set(beam[0], beam[7], beam[8], beam[9]);

        drawFullscreenQuad(ortho, identity);
    }

    private static void runDownsample(ShaderInstance shader, int srcTexId, int srcW, int srcH,
                                      RenderTarget dst, int prefilter, float threshold, float boost,
                                      Matrix4f ortho, Matrix4f identity) {
        dst.bindWrite(true);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, srcTexId);
        shader.setSampler("DiffuseSampler", srcTexId);
        var texelUniform = shader.getUniform("TexelSize");
        if (texelUniform != null) texelUniform.set(1.0f / srcW, 1.0f / srcH);
        shader.setSampler("BeforeSpells", sceneCopy.getColorTextureId());
        var preUniform = shader.getUniform("Prefilter");
        if (preUniform != null) preUniform.set((float) prefilter);
        var thrUniform = shader.getUniform("BloomThreshold");
        if (thrUniform != null) thrUniform.set(threshold);
        var boostUniform = shader.getUniform("BloomBoost");
        if (boostUniform != null) boostUniform.set(boost);
        drawFullscreenQuad(ortho, identity);
    }

    private static void runUpsample(ShaderInstance shader, int srcTexId, int srcW, int srcH,
                                    RenderTarget dst, float intensity, Matrix4f ortho, Matrix4f identity) {
        dst.bindWrite(true);
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, srcTexId);
        shader.setSampler("DiffuseSampler", srcTexId);
        var texelUniform = shader.getUniform("TexelSize");
        if (texelUniform != null) texelUniform.set(1.0f / srcW, 1.0f / srcH);
        var intUniform = shader.getUniform("BloomIntensity");
        if (intUniform != null) intUniform.set(intensity);
        drawFullscreenQuad(ortho, identity);
    }

    private static void drawFullscreenQuad(Matrix4f proj, Matrix4f mv) {
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(proj, com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.getModelViewStack().pushMatrix();
        RenderSystem.getModelViewStack().identity();
        RenderSystem.applyModelViewMatrix();

        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(0.0f, 0.0f, 0.0f).setUv(0.0f, 0.0f);
        bb.addVertex(1.0f, 0.0f, 0.0f).setUv(1.0f, 0.0f);
        bb.addVertex(1.0f, 1.0f, 0.0f).setUv(1.0f, 1.0f);
        bb.addVertex(0.0f, 1.0f, 0.0f).setUv(0.0f, 1.0f);
        BufferUploader.drawWithShader(bb.buildOrThrow());

        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
    }

    private static void ensureTargets(int w, int h) {
        if (cachedW == w && cachedH == h && mip0 != null && sceneCopy != null) {
            return;
        }
        destroyTargets();
        cachedW = w;
        cachedH = h;
        sceneCopy = new TextureTarget(w, h, false, Minecraft.ON_OSX);
        sceneCopy.setFilterMode(9729);
        mip0 = new TextureTarget(Math.max(4, w / 2), Math.max(4, h / 2), false, Minecraft.ON_OSX);
        mip1 = new TextureTarget(Math.max(2, w / 4), Math.max(2, h / 4), false, Minecraft.ON_OSX);
        mip2 = new TextureTarget(Math.max(1, w / 8), Math.max(1, h / 8), false, Minecraft.ON_OSX);
        mip0.setFilterMode(9729); // GL_LINEAR
        mip1.setFilterMode(9729);
        mip2.setFilterMode(9729);
    }

    private static void destroyTargets() {
        if (sceneCopy != null) { sceneCopy.destroyBuffers(); sceneCopy = null; }
        if (mip0 != null) { mip0.destroyBuffers(); mip0 = null; }
        if (mip1 != null) { mip1.destroyBuffers(); mip1 = null; }
        if (mip2 != null) { mip2.destroyBuffers(); mip2 = null; }
    }
}
