package com.frieren.magic.client;

import com.frieren.magic.FrierenMagic;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;
import java.util.function.Supplier;

/**
 * Registers custom GLSL core shaders and {@link RenderType}s for anime-accurate spell rendering.
 */
@OnlyIn(Dist.CLIENT)
public class FrierenShaders {

    private static ShaderInstance spellMaterialShader;
    private static final RenderType SPELL_MATERIAL = createShaderRenderType(
            "frieren_spell_material", () -> spellMaterialShader, RenderStateShard.ADDITIVE_TRANSPARENCY);

    public static RenderType spellMaterial() {
        return spellMaterialShader != null && com.frieren.magic.ModConfig.SPELL_MATERIALS.get() ? SPELL_MATERIAL : null;
    }

    private static ShaderInstance zoltraakBeamShader;
    private static ShaderInstance zoltraakLargeShader;
    private static ShaderInstance reelseidenSlashShader;
    private static ShaderInstance windVortexShader;
    private static ShaderInstance blackHoleShader;
    private static ShaderInstance judradjimLightningShader;
    private static ShaderInstance vollzanbelHellfireShader;
    private static ShaderInstance sorganeilBindingShader;
    private static ShaderInstance catastraviaHexShader;
    private static ShaderInstance catastraviaStarShader;
    private static ShaderInstance doomStarShader;
    private static ShaderInstance blackHolePostShader;
    private static ShaderInstance impactFramePostShader;
    private static ShaderInstance beamPostShader;
    private static ShaderInstance bloomDownShader;
    private static ShaderInstance bloomUpShader;

    private static ShaderInstance barrierShader;
    public static final RenderType BARRIER = createShaderRenderType(
            "frieren_barrier", () -> barrierShader, RenderStateShard.TRANSLUCENT_TRANSPARENCY);

    private static final RenderType ZOLTRAAK_BEAM_RENDER_TYPE = createShaderRenderType(
            "frieren_zoltraak_beam", () -> zoltraakBeamShader, RenderStateShard.ADDITIVE_TRANSPARENCY);

    private static final RenderType ZOLTRAAK_LARGE_RENDER_TYPE = RenderType.create(
            "frieren_zoltraak_large",
            DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,
            1536,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> zoltraakLargeShader))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_DEPTH_WRITE)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .createCompositeState(false)
    );

    private static final RenderType REELSEIDEN_SLASH_RENDER_TYPE = createShaderRenderType(
            "frieren_reelseiden_slash", () -> reelseidenSlashShader, RenderStateShard.ADDITIVE_TRANSPARENCY);

    private static final RenderType WIND_VORTEX_RENDER_TYPE = createShaderRenderType(
            "frieren_wind_vortex", () -> windVortexShader, RenderStateShard.TRANSLUCENT_TRANSPARENCY);

    private static final RenderType BLACK_HOLE_RENDER_TYPE = createShaderRenderType(
            "frieren_black_hole", () -> blackHoleShader, RenderStateShard.TRANSLUCENT_TRANSPARENCY);

    private static final RenderType JUDRADJIM_LIGHTNING_RENDER_TYPE = createShaderRenderType(
            "frieren_judradjim_lightning", () -> judradjimLightningShader, RenderStateShard.ADDITIVE_TRANSPARENCY);

    private static final RenderType VOLLZANBEL_HELLFIRE_RENDER_TYPE = createShaderRenderType(
            "frieren_vollzanbel_hellfire", () -> vollzanbelHellfireShader, RenderStateShard.TRANSLUCENT_TRANSPARENCY,
            RenderStateShard.NO_CULL, true);

    private static final RenderType VOLLZANBEL_HELLFIRE_GLOW_RENDER_TYPE = createShaderRenderType(
            "frieren_vollzanbel_hellfire_glow", () -> vollzanbelHellfireShader, RenderStateShard.ADDITIVE_TRANSPARENCY, RenderStateShard.NO_CULL);

    public static boolean isVollzanbelCullingEnabled() {
        return false; // RenderStateShard.NO_CULL en ambos RenderTypes de Vollzanbel
    }

    private static final RenderType SORGANEIL_BINDING_RENDER_TYPE = createShaderRenderType(
            "frieren_sorganeil_binding", () -> sorganeilBindingShader, RenderStateShard.ADDITIVE_TRANSPARENCY);

    private static final RenderType CATASTRAVIA_HEX_RENDER_TYPE = RenderType.create(
            "frieren_catastravia_hex",
            DefaultVertexFormat.POSITION_TEX_COLOR,
            VertexFormat.Mode.QUADS,
            1536,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> catastraviaHexShader))
                    .setTextureState(new RenderStateShard.TextureStateShard(
                            com.frieren.magic.client.renderer.BarrierLevelRenderer.HEX_CELL_TEXTURE, false, false))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .createCompositeState(false)
    );

    private static final RenderType CATASTRAVIA_STAR_RENDER_TYPE = createShaderRenderType(
            "frieren_catastravia_star", () -> catastraviaStarShader, RenderStateShard.ADDITIVE_TRANSPARENCY, RenderStateShard.NO_CULL);

    private static final RenderType DOOM_STAR_RENDER_TYPE = createShaderRenderType(
            "frieren_doom_star", () -> doomStarShader, RenderStateShard.ADDITIVE_TRANSPARENCY, RenderStateShard.NO_CULL);

    private static RenderType createShaderRenderType(String name, Supplier<ShaderInstance> shaderSupplier,
                                                     RenderStateShard.TransparencyStateShard transparency) {
        return createShaderRenderType(name, shaderSupplier, transparency, RenderStateShard.NO_CULL);
    }

    private static RenderType createShaderRenderType(String name, Supplier<ShaderInstance> shaderSupplier,
                                                     RenderStateShard.TransparencyStateShard transparency,
                                                     RenderStateShard.CullStateShard cull) {
        return createShaderRenderType(name, shaderSupplier, transparency, cull, false);
    }

    // The fire body occludes the later barrier pass. Its glow only adds colour.
    private static RenderType createShaderRenderType(String name, Supplier<ShaderInstance> shaderSupplier,
                                                     RenderStateShard.TransparencyStateShard transparency,
                                                     RenderStateShard.CullStateShard cull, boolean depthWrite) {
        return RenderType.create(
                name,
                DefaultVertexFormat.POSITION_TEX_COLOR,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(shaderSupplier))
                        .setTransparencyState(transparency)
                        .setCullState(cull)
                        .setWriteMaskState(depthWrite ? RenderStateShard.COLOR_DEPTH_WRITE : RenderStateShard.COLOR_WRITE)
                        .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                        .createCompositeState(false)
        );
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        registerCoreShader(event, "barrier", DefaultVertexFormat.POSITION_TEX_COLOR, s -> barrierShader = s);
        spellMaterialShader = null;
        registerCoreShader(event, "spell_material", DefaultVertexFormat.POSITION_TEX_COLOR, s -> spellMaterialShader = s);
        registerCoreShader(event, "zoltraak_beam", DefaultVertexFormat.POSITION_TEX_COLOR, s -> zoltraakBeamShader = s);
        registerCoreShader(event, "zoltraak_large", DefaultVertexFormat.POSITION_TEX_COLOR, s -> zoltraakLargeShader = s);
        registerCoreShader(event, "reelseiden_slash", DefaultVertexFormat.POSITION_TEX_COLOR, s -> reelseidenSlashShader = s);
        registerCoreShader(event, "wind_vortex", DefaultVertexFormat.POSITION_TEX_COLOR, s -> windVortexShader = s);
        registerCoreShader(event, "black_hole", DefaultVertexFormat.POSITION_TEX_COLOR, s -> blackHoleShader = s);
        registerCoreShader(event, "judradjim_lightning", DefaultVertexFormat.POSITION_TEX_COLOR, s -> judradjimLightningShader = s);
        registerCoreShader(event, "vollzanbel_hellfire", DefaultVertexFormat.POSITION_TEX_COLOR, s -> vollzanbelHellfireShader = s);
        registerCoreShader(event, "sorganeil_binding", DefaultVertexFormat.POSITION_TEX_COLOR, s -> sorganeilBindingShader = s);
        registerCoreShader(event, "catastravia_hex", DefaultVertexFormat.POSITION_TEX_COLOR, s -> catastraviaHexShader = s);
        registerCoreShader(event, "catastravia_star", DefaultVertexFormat.POSITION_TEX_COLOR, s -> catastraviaStarShader = s);
        registerCoreShader(event, "doom_star", DefaultVertexFormat.POSITION_TEX_COLOR, s -> doomStarShader = s);
        registerCoreShader(event, "black_hole_post", DefaultVertexFormat.POSITION_TEX, s -> blackHolePostShader = s);
        registerCoreShader(event, "impact_frame_post", DefaultVertexFormat.POSITION_TEX, s -> impactFramePostShader = s);
        registerCoreShader(event, "beam_post", DefaultVertexFormat.POSITION_TEX, s -> beamPostShader = s);
        registerCoreShader(event, "bloom_down", DefaultVertexFormat.POSITION_TEX, s -> bloomDownShader = s);
        registerCoreShader(event, "bloom_up", DefaultVertexFormat.POSITION_TEX, s -> bloomUpShader = s);
    }

    private static void registerCoreShader(RegisterShadersEvent event, String name,
                                           VertexFormat format,
                                           java.util.function.Consumer<ShaderInstance> setter) {
        try {
            event.registerShader(
                    new ShaderInstance(
                            event.getResourceProvider(),
                            ResourceLocation.fromNamespaceAndPath(FrierenMagic.MOD_ID, name),
                            format
                    ),
                    setter
            );
        } catch (IOException e) {
            FrierenMagic.LOGGER.error("Failed to register custom shader: {}", name, e);
        }
    }

    public static RenderType getZoltraakBeamRenderType() {
        return ZOLTRAAK_BEAM_RENDER_TYPE;
    }

    public static void applyZoltraakBeamUniforms(boolean rapid) {
        if (zoltraakBeamShader == null) return;
        float glow = rapid
                ? com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_GLOW_INTENSITY.get().floatValue()
                : com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_GLOW_INTENSITY.get().floatValue();
        String hex = rapid
                ? com.frieren.magic.ModConfig.ZOLTRAAK_RAPID_EDGE_COLOR.get()
                : com.frieren.magic.ModConfig.ZOLTRAAK_SINGLE_EDGE_COLOR.get();
        setUniform1f(zoltraakBeamShader, "GlowIntensity", glow);
        setUniform3fHex(zoltraakBeamShader, "EdgeColor", hex, 0.22f, 0.74f, 0.97f);
    }

    public static RenderType getZoltraakLargeRenderType() {
        return ZOLTRAAK_LARGE_RENDER_TYPE;
    }

    public static void applyZoltraakLargeUniforms(float expandProgress, net.minecraft.world.phys.Vec3 direction,
                                                   com.frieren.magic.spell.BarrierPlane.Contact contact,
                                                   net.minecraft.world.phys.Vec3 camera) {
        if (zoltraakLargeShader == null) return;
        var clip = zoltraakLargeShader.getUniform("ShieldPlane");
        if (clip != null) {
            if (contact == null) clip.set(0f, 0f, 0f, 1f);
            else {
                var n = contact.normal();
                clip.set((float)n.x, (float)n.y, (float)n.z, (float)n.dot(camera.subtract(contact.point())) - .025f);
            }
        }
        var axis = zoltraakLargeShader.getUniform("BeamAxis");
        if (axis != null) axis.set((float) direction.x, (float) direction.y, (float) direction.z);
        setUniform1f(zoltraakLargeShader, "GlowIntensity", com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_GLOW_INTENSITY.get().floatValue());
        setUniform3fHex(zoltraakLargeShader, "RimColor", com.frieren.magic.ModConfig.ZOLTRAAK_LARGE_RIM_COLOR.get(), 0.91f, 0.96f, 1.0f);
        setUniform1f(zoltraakLargeShader, "ExpandProgress", expandProgress);
    }

    public static RenderType getReelseidenSlashRenderType() {
        return REELSEIDEN_SLASH_RENDER_TYPE;
    }

    public static RenderType getWindVortexRenderType() {
        return WIND_VORTEX_RENDER_TYPE;
    }

    public static RenderType getBlackHoleRenderType() {
        return BLACK_HOLE_RENDER_TYPE;
    }

    public static void clipLightning(com.frieren.magic.spell.BarrierPlane.Contact contact,
                                     net.minecraft.world.phys.Vec3 camera) {
        if (judradjimLightningShader == null) return;
        var plane = judradjimLightningShader.getUniform("ShieldPlane");
        if (plane == null) return;
        if (contact == null) plane.set(0f,0f,0f,1f);
        else {
            var n = contact.normal();
            plane.set((float)n.x, (float)n.y, (float)n.z, (float)n.dot(camera.subtract(contact.point()))-.03f);
        }
    }

    public static RenderType getJudradjimLightningRenderType() {
        return JUDRADJIM_LIGHTNING_RENDER_TYPE;
    }

    public static RenderType getVollzanbelHellfireRenderType() {
        return VOLLZANBEL_HELLFIRE_RENDER_TYPE;
    }

    public static RenderType getVollzanbelHellfireGlowRenderType() {
        return VOLLZANBEL_HELLFIRE_GLOW_RENDER_TYPE;
    }

    /**
     * Configura los uniforms del shader cel-shaded de Vollzanbel desde {@link com.frieren.magic.ModConfig}.
     */
    public static void applyVollzanbelUniforms(float passMode) {
        if (vollzanbelHellfireShader == null) return;
        setUniform1f(vollzanbelHellfireShader, "StepFps", com.frieren.magic.ModConfig.VOLLZANBEL_ANIMATION_FPS.get().floatValue());
        setUniform1f(vollzanbelHellfireShader, "PassMode", passMode);
        setUniform1f(vollzanbelHellfireShader, "GlowIntensity", com.frieren.magic.ModConfig.VOLLZANBEL_GLOW_INTENSITY.get().floatValue());
        setUniform1f(vollzanbelHellfireShader, "PulseFreq", com.frieren.magic.ModConfig.VOLLZANBEL_PULSE_FREQUENCY_HZ.get().floatValue());

        setUniform3fHex(vollzanbelHellfireShader, "CoreColor", com.frieren.magic.ModConfig.VOLLZANBEL_CORE_COLOR.get(), 0.039f, 0.0f, 0.020f);
        setUniform3fHex(vollzanbelHellfireShader, "ShadowColorA", com.frieren.magic.ModConfig.VOLLZANBEL_SHADOW_COLOR_A.get(), 0.165f, 0.122f, 0.561f);
        setUniform3fHex(vollzanbelHellfireShader, "ShadowColorB", com.frieren.magic.ModConfig.VOLLZANBEL_SHADOW_COLOR_B.get(), 0.353f, 0.176f, 0.612f);
        setUniform3fHex(vollzanbelHellfireShader, "BodyColorA", com.frieren.magic.ModConfig.VOLLZANBEL_BODY_COLOR_A.get(), 0.831f, 0.0f, 0.102f);
        setUniform3fHex(vollzanbelHellfireShader, "BodyColorB", com.frieren.magic.ModConfig.VOLLZANBEL_BODY_COLOR_B.get(), 1.0f, 0.165f, 0.227f);
        setUniform3fHex(vollzanbelHellfireShader, "RimColorA", com.frieren.magic.ModConfig.VOLLZANBEL_RIM_COLOR_A.get(), 1.0f, 0.604f, 0.659f);
        setUniform3fHex(vollzanbelHellfireShader, "RimColorB", com.frieren.magic.ModConfig.VOLLZANBEL_RIM_COLOR_B.get(), 1.0f, 1.0f, 1.0f);
    }

    private static void setUniform1f(ShaderInstance shader, String name, float val) {
        var u = shader.getUniform(name);
        if (u != null) u.set(val);
    }

    private static void setUniform3fHex(ShaderInstance shader, String name, String hex, float defR, float defG, float defB) {
        var u = shader.getUniform(name);
        if (u != null) {
            float[] rgb = com.frieren.magic.ModConfig.parseHexRgb(hex, defR, defG, defB);
            u.set(rgb[0], rgb[1], rgb[2]);
        }
    }

    public static RenderType getSorganeilBindingRenderType() {
        return SORGANEIL_BINDING_RENDER_TYPE;
    }

    public static RenderType getCatastraviaHexRenderType() {
        return CATASTRAVIA_HEX_RENDER_TYPE;
    }

    public static void applyCatastraviaHexUniforms() {
        if (catastraviaHexShader == null) return;
        setUniform1f(catastraviaHexShader, "StepFps", 12.0f);
    }

    public static RenderType getCatastraviaStarRenderType() {
        return CATASTRAVIA_STAR_RENDER_TYPE;
    }

    public static void applyCatastraviaStarUniforms() {
        if (catastraviaStarShader == null) return;
        setUniform1f(catastraviaStarShader, "DebugMode",
                com.frieren.magic.ModConfig.CATASTRAVIA_DEBUG_QUADS.get() ? 1.0f : 0.0f);
        setUniform1f(catastraviaStarShader, "MaxIntensity", 2.5f);
    }

    public static RenderType getDoomStarRenderType() {
        return DOOM_STAR_RENDER_TYPE;
    }

    public static void applyDoomStarUniforms(float timeSec) {
        if (doomStarShader == null) return;
        setUniform1f(doomStarShader, "DebugMode",
                com.frieren.magic.ModConfig.DOOM_DEBUG_FLAT.get() ? 1.0f : 0.0f);
        setUniform1f(doomStarShader, "TimeSec", timeSec);
    }

    public static ShaderInstance getBlackHolePostShader() {
        return blackHolePostShader;
    }

    public static ShaderInstance getImpactFramePostShader() {
        return impactFramePostShader;
    }

    public static ShaderInstance getBeamPostShader() {
        return beamPostShader;
    }

    public static ShaderInstance getBloomDownShader() {
        return bloomDownShader;
    }

    public static ShaderInstance getBloomUpShader() {
        return bloomUpShader;
    }
}
