package com.frieren.magic;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuración del mod Frieren Magic (parámetros de Vollzanbel y efectos visuales).
 */
public class ModConfig {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue SPELL_MATERIALS;
    public static final ModConfigSpec.DoubleValue SPELL_BLOOM;

    // ─── Vollzanbel: Gameplay ───
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_RANGE;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_REACH_SCALE;
    public static double fireReach() {
        return Math.min(64., VOLLZANBEL_RANGE.get() * VOLLZANBEL_REACH_SCALE.get());
    }
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_CONE_RADIUS;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_FOCUS_RADIUS;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_CONE_HALF_ANGLE;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_PULSE_FREQUENCY_HZ;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_PULSE_SCALE;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_TICK_DAMAGE;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_BURST_DAMAGE;
    public static final ModConfigSpec.BooleanValue VOLLZANBEL_ALLOW_BLOCK_MELTING;

    // ─── Vollzanbel: Estilo Visual Cel, Físicas & Glow ───
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_CIRCLE_DIAMETER;
    public static final ModConfigSpec.IntValue VOLLZANBEL_ANIMATION_FPS;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_GLOW_INTENSITY;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_BLOOM_THRESHOLD;
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_QUALITY;
    public static final ModConfigSpec.IntValue VOLLZANBEL_MAX_PARTICLES_PER_TICK;
    public static final ModConfigSpec.IntValue VOLLZANBEL_MAX_PARTICLES_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_PARTICLE_RENDER_DISTANCE;
    public static final ModConfigSpec.BooleanValue VOLLZANBEL_RED_OVERLAY;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_FLAME_OPACITY;
    public static final ModConfigSpec.DoubleValue VOLLZANBEL_OVERLAY_OPACITY;
    public static final ModConfigSpec.BooleanValue VOLLZANBEL_DEBUG_AXES;
    public static final ModConfigSpec.BooleanValue VOLLZANBEL_DEBUG_CONE;

    // ─── Vollzanbel: Paleta de 4 bandas cel (Hex #RRGGBB) ───
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_CORE_COLOR;
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_SHADOW_COLOR_A;
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_SHADOW_COLOR_B;
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_BODY_COLOR_A;
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_BODY_COLOR_B;
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_RIM_COLOR_A;
    public static final ModConfigSpec.ConfigValue<String> VOLLZANBEL_RIM_COLOR_B;

    // ─── Zoltraak: Large (Black Variant) ───
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_RANGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_HIT_RADIUS;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_TICK_DAMAGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_BURST_DAMAGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_KNOCKBACK;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_BELL_RADIUS;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_SCALE, LARGE_MAGNIFICATION;

    public static float largeBell() {
        return (float)(ZOLTRAAK_LARGE_BELL_RADIUS.get() * ZOLTRAAK_LARGE_SCALE.get() * LARGE_MAGNIFICATION.get());
    }
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_CYLINDER_RADIUS;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_GLOW_INTENSITY;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_BLOOM_THRESHOLD;
    public static final ModConfigSpec.ConfigValue<String> ZOLTRAAK_LARGE_RING_COLOR;
    public static final ModConfigSpec.ConfigValue<String> ZOLTRAAK_LARGE_RIM_COLOR;
    public static final ModConfigSpec.BooleanValue ZOLTRAAK_LARGE_GROUND_FLASH;
    public static final ModConfigSpec.BooleanValue LARGE_SIDE_CAMERA;
    public static final ModConfigSpec.BooleanValue ZOLTRAAK_LARGE_SCREEN_SHAKE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_SHAKE_INTENSITY;
    public static final ModConfigSpec.BooleanValue ZOLTRAAK_LARGE_FOV_KICK;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_FOV_KICK_DEGREES;
    public static final ModConfigSpec.ConfigValue<String> ZOLTRAAK_LARGE_QUALITY;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_WAVE1_AMP;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_WAVE1_SPEED;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_WAVE2_AMP;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_GLOBAL_PULSE_AMP;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_GLOBAL_PULSE_HZ;
    public static final ModConfigSpec.IntValue ZOLTRAAK_LARGE_RING_COUNT;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_RING_INTERVAL_SEC;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_RING_SPEED;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_CHARGE_SEC;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_EXPAND_SPEED;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_LARGE_RETRACT_SEC;

    // ─── Zoltraak: Rapid ───
    public static final ModConfigSpec.IntValue ZOLTRAAK_RAPID_CIRCLE_COUNT;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_RAPID_DAMAGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_RAPID_RANGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_RAPID_GLOW_INTENSITY;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_RAPID_BLOOM_THRESHOLD;
    public static final ModConfigSpec.ConfigValue<String> ZOLTRAAK_RAPID_EDGE_COLOR;

    // ─── Zoltraak: Single ───
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_SINGLE_TICK_DAMAGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_SINGLE_BURST_DAMAGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_SINGLE_RANGE;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_SINGLE_GLOW_INTENSITY;
    public static final ModConfigSpec.DoubleValue ZOLTRAAK_SINGLE_BLOOM_THRESHOLD;
    public static final ModConfigSpec.ConfigValue<String> ZOLTRAAK_SINGLE_EDGE_COLOR;
    public static final ModConfigSpec.BooleanValue ZOLTRAAK_DEBUG_AXES;

    // ─── Catastravia ───
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_MANA_COST;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_CHARGE_SEC;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_RANGE;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_NEEDLE_DAMAGE;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_FLASH_ENABLED;
    public static final ModConfigSpec.ConfigValue<String> CATASTRAVIA_QUALITY;
    public static final ModConfigSpec.IntValue CATASTRAVIA_MAX_PARTICLES_PER_TICK;
    public static final ModConfigSpec.IntValue CATASTRAVIA_MAX_PARTICLES_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_RENDER_DISTANCE;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_DEBUG_MESSAGES;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_BLOOM_DISABLED;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_DEBUG_QUADS;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_DEBUG_LAYER_HUD;
    public static final ModConfigSpec.IntValue CATASTRAVIA_FOCI_COUNT;
    public static final ModConfigSpec.IntValue CATASTRAVIA_CADENCE_TICKS;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_BURST_DURATION_SEC;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_SPREAD_DEG;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_NEEDLE_SPEED;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_NEEDLE_LIFE_SEC;
    public static final ModConfigSpec.DoubleValue CATASTRAVIA_NEEDLE_LENGTH;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_IGNORE_INVULNERABILITY;
    public static final ModConfigSpec.IntValue CATASTRAVIA_MAX_NEEDLES_PER_PLAYER;
    public static final ModConfigSpec.IntValue CATASTRAVIA_MAX_NEEDLES_PER_TICK;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_DEBUG_NEEDLES_HUD;
    public static final ModConfigSpec.BooleanValue CATASTRAVIA_DEBUG_FLAT_NEEDLES;

    // ─── Doom (Cataclismo) ───
    public static final ModConfigSpec.DoubleValue DOOM_MANA_COST;
    public static final ModConfigSpec.DoubleValue DOOM_COOLDOWN_SEC;
    public static final ModConfigSpec.DoubleValue DOOM_FINAL_RS;
    public static final ModConfigSpec.DoubleValue DOOM_PULL_RADIUS;
    public static final ModConfigSpec.IntValue DOOM_CONSUME_RADIUS;
    public static final ModConfigSpec.DoubleValue DOOM_SUCTION_DURATION_SEC;
    public static final ModConfigSpec.IntValue DOOM_MAX_BLOCKS_PER_TICK;
    public static final ModConfigSpec.DoubleValue DOOM_CORE_DAMAGE;
    public static final ModConfigSpec.DoubleValue DOOM_SUPERNOVA_DAMAGE;
    public static final ModConfigSpec.DoubleValue DOOM_SUPERNOVA_RADIUS;
    public static final ModConfigSpec.IntValue DOOM_SUPERNOVA_CRATER;
    public static final ModConfigSpec.ConfigValue<String> DOOM_QUALITY;
    public static final ModConfigSpec.DoubleValue DOOM_RES_SCALE;
    public static final ModConfigSpec.BooleanValue DOOM_IMPACT_FRAMES_ENABLED;
    public static final ModConfigSpec.DoubleValue DOOM_IMPACT_FRAME_INTENSITY;
    public static final ModConfigSpec.BooleanValue DOOM_DEBUG_FLAT;
    public static final ModConfigSpec.BooleanValue DOOM_DEBUG_HUD;

    // ─── AonDor (Elantris) ───
    public static final ModConfigSpec.DoubleValue AONDOR_AIR_PLANE_DISTANCE;
    public static final ModConfigSpec.IntValue AONDOR_MAX_STROKES;
    public static final ModConfigSpec.IntValue AONDOR_MAX_POINTS_PER_STROKE;
    public static final ModConfigSpec.DoubleValue AONDOR_RDP_EPSILON;
    public static final ModConfigSpec.DoubleValue AONDOR_DISSIPATE_SEC;
    public static final ModConfigSpec.BooleanValue AONDOR_REQUIRE_ELANTRIAN;
    public static final ModConfigSpec.BooleanValue AONDOR_CANCEL_ON_DAMAGE;
    public static final ModConfigSpec.BooleanValue AONDOR_EASY_MODE;
    public static final ModConfigSpec.BooleanValue AONDOR_DEBUG_PLANE;
    public static final ModConfigSpec.DoubleValue AONDOR_VISIBILITY_RADIUS;
    public static final ModConfigSpec.BooleanValue AONDOR_SYNC_LIVE_STROKES;
    public static final ModConfigSpec.DoubleValue AONDOR_MAX_ACTIVATIONS_PER_SEC;
    public static final ModConfigSpec.ConfigValue<String> AONDOR_TOLERANCE;
    public static final ModConfigSpec.DoubleValue AONDOR_EHE_DURATION_SEC;
    public static final ModConfigSpec.DoubleValue AONDOR_EDO_DURATION_SEC;
    public static final ModConfigSpec.DoubleValue AONDOR_ASHE_DURATION_SEC;
    public static final ModConfigSpec.DoubleValue AONDOR_TIA_MAX_RANGE;
    public static final ModConfigSpec.BooleanValue AONDOR_TIA_SAFE_CHECK;
    public static final ModConfigSpec.BooleanValue AONDOR_TIA_RISK_ENABLED;
    public static final ModConfigSpec.BooleanValue AONDOR_REQUIRE_LEARNED;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("spellVisuals");
        SPELL_MATERIALS = b.comment("Materiales GLSL de pétalos, estelas, hielo y destellos.")
                .define("proceduralMaterials", true);
        SPELL_BLOOM = b.comment("Intensidad del halo selectivo de Frieren. Cero desactiva la captura.")
                .defineInRange("selectiveBloom", 0.38, 0.0, 1.0);
        b.pop();

        b.push("vollzanbel");

        b.push("gameplay");
        VOLLZANBEL_RANGE = b.comment("Longitud máxima del cono de Vollzanbel en bloques (16.0 por defecto).")
                .defineInRange("range", 16.0, 4.0, 32.0);
        VOLLZANBEL_REACH_SCALE = b.comment("Multiplicador del alcance base de Vollzanbel. Máximo efectivo de 64 bloques.")
                .defineInRange("reachScale", 2., .5, 4.);
        VOLLZANBEL_CONE_RADIUS = b.comment("Radio auxiliar legado (el cono usa focusRadius + coneHalfAngle).")
                .defineInRange("coneRadius", 3.0, 1.0, 12.0);
        VOLLZANBEL_FOCUS_RADIUS = b.comment("Radio inicial del cono en el foco del círculo mágico (~0.15).")
                .defineInRange("focusRadius", 0.15, 0.05, 0.6);
        VOLLZANBEL_CONE_HALF_ANGLE = b.comment("Semiángulo del cono de fuego en grados (~12-18°).")
                .defineInRange("coneHalfAngleDeg", 15.0, 6.0, 35.0);
        VOLLZANBEL_PULSE_FREQUENCY_HZ = b.comment("Frecuencia del pulso de oleadas de fuego en Hz (~2-3 Hz).")
                .defineInRange("pulseFrequencyHz", 2.5, 0.5, 8.0);
        VOLLZANBEL_PULSE_SCALE = b.comment("Amplitud de expansión radial del cono en cada pulso.")
                .defineInRange("pulseScale", 0.22, 0.0, 0.6);
        VOLLZANBEL_TICK_DAMAGE = b.comment("Daño base por cada 2 ticks al mantener Vollzanbel (modulado por el pulso).")
                .defineInRange("tickDamage", 7.0, 0.5, 100.0);
        VOLLZANBEL_BURST_DAMAGE = b.comment("Daño base del estallido al lanzar Vollzanbel.")
                .defineInRange("burstDamage", 22.0, 1.0, 200.0);
        VOLLZANBEL_ALLOW_BLOCK_MELTING = b.comment("Permite prender/fundir bloques al impactar (siempre respeta mobGriefing).")
                .define("allowBlockMelting", true);
        b.pop();

        b.push("visuals");
        VOLLZANBEL_CIRCLE_DIAMETER = b.comment("Diámetro del círculo mágico de Vollzanbel en bloques (~1.2 recomendado).")
                .defineInRange("circleDiameter", 1.2, 0.4, 4.0);
        VOLLZANBEL_ANIMATION_FPS = b.comment("FPS escalonados de la animación cel ('en unos'). Por defecto 12 fps.")
                .defineInRange("animationFps", 12, 4, 60);
        VOLLZANBEL_GLOW_INTENSITY = b.comment("Intensidad de glow en la pasada aditiva (rojo, filo rosado y chispas).")
                .defineInRange("glowIntensity", 1.35, 0.2, 4.0);
        VOLLZANBEL_BLOOM_THRESHOLD = b.comment("Umbral de bloom específico cuando Vollzanbel está activo.")
                .defineInRange("bloomThreshold", 0.74, 0.1, 0.98);
        VOLLZANBEL_QUALITY = b.comment("Calidad de partículas de fuego: LOW, MEDIUM o HIGH.")
                .define("quality", "HIGH");
        VOLLZANBEL_MAX_PARTICLES_PER_TICK = b.comment("Máximo de partículas de fuego generadas por tick.")
                .defineInRange("maxParticlesPerTick", 18, 2, 64);
        VOLLZANBEL_MAX_PARTICLES_PER_PLAYER = b.comment("Máximo de partículas activas simultáneas por jugador.")
                .defineInRange("maxParticlesPerPlayer", 180, 20, 600);
        VOLLZANBEL_PARTICLE_RENDER_DISTANCE = b.comment("Distancia máxima de renderizado de partículas de fuego.")
                .defineInRange("particleRenderDistance", 48.0, 12.0, 128.0);
        VOLLZANBEL_RED_OVERLAY = b.comment("Activa el tinte rojo y viñeta oscura en la pantalla del lanzador.")
                .define("redOverlay", true);
        VOLLZANBEL_FLAME_OPACITY = b.comment("Opacidad por capa de las llamas y fugas de Vollzanbel.").defineInRange("flameOpacity", .72, 0., 1.);
        VOLLZANBEL_OVERLAY_OPACITY = b.comment("Opacidad del tinte rojo/viñeta en pantalla (0.0 a 1.0).")
                .defineInRange("overlayOpacity", 0.45, 0.0, 1.0);
        VOLLZANBEL_DEBUG_AXES = b.comment("Dibuja ejes XYZ y punto de origen del efecto Vollzanbel para depuración.")
                .define("debugAxes", false);
        VOLLZANBEL_DEBUG_CONE = b.comment("Dibuja el eje central, origen y malla del cono de daño para depuración.")
                .define("debugCone", false);
        b.pop();

        b.push("colors");
        VOLLZANBEL_CORE_COLOR = b.comment("Banda 1: Núcleo casi negro (no brilla).")
                .define("coreColor", "#0a0005");
        VOLLZANBEL_SHADOW_COLOR_A = b.comment("Banda 2A: Sombra azul/violeta oscura.")
                .define("shadowColorA", "#2a1f8f");
        VOLLZANBEL_SHADOW_COLOR_B = b.comment("Banda 2B: Sombra violeta media.")
                .define("shadowColorB", "#5a2d9c");
        VOLLZANBEL_BODY_COLOR_A = b.comment("Banda 3A: Cuerpo rojo intenso.")
                .define("bodyColorA", "#d4001a");
        VOLLZANBEL_BODY_COLOR_B = b.comment("Banda 3B: Cuerpo rojo vivo.")
                .define("bodyColorB", "#ff2a3a");
        VOLLZANBEL_RIM_COLOR_A = b.comment("Banda 4A: Filo rosado brillante.")
                .define("rimColorA", "#ff9aa8");
        VOLLZANBEL_RIM_COLOR_B = b.comment("Banda 4B: Filo blanco incandescente.")
                .define("rimColorB", "#ffffff");
        b.pop();

        b.pop();

        b.push("zoltraak");

        b.push("large");
        ZOLTRAAK_LARGE_RANGE = b.comment("Alcance máximo de Zoltraak Large en bloques.")
                .defineInRange("range", 64.0, 16.0, 128.0);
        ZOLTRAAK_LARGE_HIT_RADIUS = b.comment("Radio de impacto de Zoltraak Large.")
                .defineInRange("hitRadius", 3.2, 1.0, 8.0);
        ZOLTRAAK_LARGE_TICK_DAMAGE = b.comment("Daño cada 2 ticks de Zoltraak Large.")
                .defineInRange("tickDamage", 9.5, 1.0, 100.0);
        ZOLTRAAK_LARGE_BURST_DAMAGE = b.comment("Daño del disparo/estallido de Zoltraak Large.")
                .defineInRange("burstDamage", 45.0, 1.0, 200.0);
        ZOLTRAAK_LARGE_KNOCKBACK = b.comment("Fuerza de retroceso aplicada a los mobs alcanzados por Zoltraak Large.")
                .defineInRange("knockback", 0.05, 0.0, 6.0);
        LARGE_MAGNIFICATION = b.comment("Multiplicador visual adicional. 1 recupera el tamaño anterior.")
                .defineInRange("magnification", 1.8, 0.5, 3.0);
        ZOLTRAAK_LARGE_SCALE = b.comment("Escala visual del sello, cuerpo y aros. El radio de daño se configura con hitRadius.")
                .defineInRange("visualScale", 2.1, 0.5, 3.0);
        ZOLTRAAK_LARGE_BELL_RADIUS = b.comment("Radio de la campana inicial (trompeta) de Zoltraak Large.")
                .defineInRange("bellRadius", 1.7, 0.8, 8.0);
        ZOLTRAAK_LARGE_CYLINDER_RADIUS = b.comment("Radio del cilindro largo de Zoltraak Large.")
                .defineInRange("cylinderRadius", 0.8, 0.3, 4.0);
        ZOLTRAAK_LARGE_GLOW_INTENSITY = b.comment("Intensidad de glow de aros, borde y runas en Zoltraak Large.")
                .defineInRange("glowIntensity", 1.35, 0.2, 4.0);
        ZOLTRAAK_LARGE_BLOOM_THRESHOLD = b.comment("Umbral de bloom específico cuando Zoltraak Large está activo.")
                .defineInRange("bloomThreshold", 0.62, 0.1, 0.95);
        ZOLTRAAK_LARGE_RING_COLOR = b.comment("Color de los aros de choque elípticos (#RRGGBB).")
                .define("ringColor", "#ffffff");
        ZOLTRAAK_LARGE_RIM_COLOR = b.comment("Color del borde/motas del haz negro (#RRGGBB).")
                .define("rimColor", "#e8f6ff");
        ZOLTRAAK_LARGE_GROUND_FLASH = b.comment("Breve destello rojizo en el suelo cerca de la base al disparar Large.")
                .define("groundFlash", true);
        LARGE_SIDE_CAMERA = b.comment("Encuadre lateral automático durante Zoltraak Large. F5 cancela el encuadre actual.").define("sideCamera", true);
        ZOLTRAAK_LARGE_SCREEN_SHAKE = b.comment("Activa screen shake al disparar Zoltraak Large.")
                .define("screenShake", true);
        ZOLTRAAK_LARGE_SHAKE_INTENSITY = b.comment("Intensidad del screen shake de Zoltraak Large.")
                .defineInRange("screenShakeIntensity", 0.65, 0.0, 3.0);
        ZOLTRAAK_LARGE_FOV_KICK = b.comment("Activa FOV kick al disparar Zoltraak Large.")
                .define("fovKick", true);
        ZOLTRAAK_LARGE_FOV_KICK_DEGREES = b.comment("Grados de FOV kick al disparar Zoltraak Large.")
                .defineInRange("fovKickDegrees", 6.5, 0.0, 25.0);
        ZOLTRAAK_LARGE_QUALITY = b.comment("Calidad de malla y partículas de Zoltraak Large: LOW, MEDIUM o HIGH.")
                .define("quality", "HIGH");
        ZOLTRAAK_LARGE_WAVE1_AMP = b.comment("Amplitud de onda viajera 1 en el perfil de Zoltraak Large.")
                .defineInRange("wave1Amp", 0.08, 0.0, 0.30);
        ZOLTRAAK_LARGE_WAVE1_SPEED = b.comment("Velocidad de onda viajera 1 en bloques/s.")
                .defineInRange("wave1Speed", 15.0, 1.0, 60.0);
        ZOLTRAAK_LARGE_WAVE2_AMP = b.comment("Amplitud de onda de ruido de baja frecuencia 2.")
                .defineInRange("wave2Amp", 0.06, 0.0, 0.30);
        ZOLTRAAK_LARGE_GLOBAL_PULSE_AMP = b.comment("Amplitud del pulso global de respiración del haz.")
                .defineInRange("globalPulseAmp", 0.04, 0.0, 0.25);
        ZOLTRAAK_LARGE_GLOBAL_PULSE_HZ = b.comment("Frecuencia del pulso global en Hz.")
                .defineInRange("globalPulseHz", 3.0, 0.5, 10.0);
        ZOLTRAAK_LARGE_RING_COUNT = b.comment("Número de aros blancos simultáneos en Zoltraak Large.")
                .defineInRange("ringCount", 4, 1, 8);
        ZOLTRAAK_LARGE_RING_INTERVAL_SEC = b.comment("Intervalo de emisión de aros blancos en segundos.")
                .defineInRange("ringIntervalSec", 0.30, 0.1, 2.0);
        ZOLTRAAK_LARGE_RING_SPEED = b.comment("Velocidad de los aros blancos en bloques/s.")
                .defineInRange("ringSpeed", 40.0, 5.0, 120.0);
        ZOLTRAAK_LARGE_CHARGE_SEC = b.comment("Duración de la fase de carga inicial en segundos.")
                .defineInRange("chargeSec", 0.30, 0.0, 2.0);
        ZOLTRAAK_LARGE_EXPAND_SPEED = b.comment("Velocidad de expansión inicial del haz en bloques/s.")
                .defineInRange("expandSpeed", 60.0, 10.0, 200.0);
        ZOLTRAAK_LARGE_RETRACT_SEC = b.comment("Duración de la retracción al soltar en segundos.")
                .defineInRange("retractSec", 0.20, 0.05, 1.0);
        b.pop();

        b.push("rapid");
        ZOLTRAAK_RAPID_CIRCLE_COUNT = b.comment("Número de círculos mágicos en el arco frontal (6-10 recomendado).")
                .defineInRange("circleCount", 8, 3, 16);
        ZOLTRAAK_RAPID_DAMAGE = b.comment("Daño por disparo de Zoltraak Rapid.")
                .defineInRange("damage", 13.0, 1.0, 100.0);
        ZOLTRAAK_RAPID_RANGE = b.comment("Recorrido máximo por proyectil de Zoltraak Rapid.")
                .defineInRange("range", 48.0, 12.0, 96.0);
        ZOLTRAAK_RAPID_GLOW_INTENSITY = b.comment("Intensidad de glow de los rayos Rapid.")
                .defineInRange("glowIntensity", 1.35, 0.2, 4.0);
        ZOLTRAAK_RAPID_BLOOM_THRESHOLD = b.comment("Umbral de bloom para Zoltraak Rapid (solo brilla el núcleo blanco).")
                .defineInRange("bloomThreshold", 0.78, 0.1, 0.98);
        ZOLTRAAK_RAPID_EDGE_COLOR = b.comment("Color del borde cian de los rayos Rapid (#RRGGBB).")
                .define("edgeColor", "#38bdf8");
        b.pop();

        b.push("single");
        ZOLTRAAK_SINGLE_TICK_DAMAGE = b.comment("Daño por cada 2 ticks de Zoltraak Single.")
                .defineInRange("tickDamage", 4.5, 0.5, 100.0);
        ZOLTRAAK_SINGLE_BURST_DAMAGE = b.comment("Daño base del disparo Single.")
                .defineInRange("burstDamage", 18.0, 1.0, 200.0);
        ZOLTRAAK_SINGLE_RANGE = b.comment("Alcance máximo de Zoltraak Single.")
                .defineInRange("range", 64.0, 12.0, 128.0);
        ZOLTRAAK_SINGLE_GLOW_INTENSITY = b.comment("Intensidad de glow del rayo Single.")
                .defineInRange("glowIntensity", 1.25, 0.2, 4.0);
        ZOLTRAAK_SINGLE_BLOOM_THRESHOLD = b.comment("Umbral de bloom para Zoltraak Single.")
                .defineInRange("bloomThreshold", 0.76, 0.1, 0.98);
        ZOLTRAAK_SINGLE_EDGE_COLOR = b.comment("Color del borde eléctrico de Zoltraak Single (#RRGGBB).")
                .define("edgeColor", "#38bdf8");
        ZOLTRAAK_DEBUG_AXES = b.comment("Dibuja ejes XYZ y punto de origen del rayo Zoltraak para depuración.")
                .define("debugAxes", false);
        b.pop();

        b.pop();

        b.push("catastravia");
        CATASTRAVIA_MANA_COST = b.comment("Coste de maná muy alto para Catastravia.")
                .defineInRange("manaCost", 180.0, 10.0, 1000.0);
        CATASTRAVIA_CHARGE_SEC = b.comment("Duración de la fase de carga inicial en segundos (~3.0s).")
                .defineInRange("chargeSec", 3.0, 0.5, 10.0);
        CATASTRAVIA_RANGE = b.comment("Alcance máximo de fijación de objetivo de Catastravia en bloques.")
                .defineInRange("range", 48.0, 8.0, 128.0);
        CATASTRAVIA_NEEDLE_DAMAGE = b.comment("Daño de las agujas de luz perforantes de Catastravia.")
                .defineInRange("needleDamage", 14.0, 1.0, 200.0);
        CATASTRAVIA_FLASH_ENABLED = b.comment("Activa el flash blanco en pantalla (desactívalo por fotosensibilidad).")
                .define("flashEnabled", true);
        CATASTRAVIA_QUALITY = b.comment("Calidad de efectos de Catastravia: LOW, MEDIUM o HIGH.")
                .define("quality", "HIGH");
        CATASTRAVIA_MAX_PARTICLES_PER_TICK = b.comment("Máximo de partículas de Catastravia por tick.")
                .defineInRange("maxParticlesPerTick", 32, 4, 128);
        CATASTRAVIA_MAX_PARTICLES_PER_PLAYER = b.comment("Máximo de partículas activas de Catastravia por jugador.")
                .defineInRange("maxParticlesPerPlayer", 240, 20, 1000);
        CATASTRAVIA_RENDER_DISTANCE = b.comment("Distancia máxima de renderizado y sincronización de Catastravia.")
                .defineInRange("renderDistance", 64.0, 16.0, 160.0);
        CATASTRAVIA_DEBUG_MESSAGES = b.comment("Muestra mensajes de depuración de fases de Catastravia en chat.")
                .define("debugMessages", false);
        CATASTRAVIA_BLOOM_DISABLED = b.comment("Depuración (i): desactiva el post-procesado Bloom solo para Catastravia.")
                .define("disableBloom", false);
        CATASTRAVIA_DEBUG_QUADS = b.comment("Depuración (ii): dibuja los quads del foco de Catastravia en color plano con contorno.")
                .define("debugQuads", false);
        CATASTRAVIA_DEBUG_LAYER_HUD = b.comment("Depuración (iii): muestra en pantalla el número de capas activas en el foco de Catastravia.")
                .define("debugLayerHud", false);
        CATASTRAVIA_FOCI_COUNT = b.comment("Número de focos/estrellas emisoras que orbitan al lanzador en Catastravia.")
                .defineInRange("fociCount", 10, 1, 20);
        CATASTRAVIA_CADENCE_TICKS = b.comment("Cadencia de disparo por foco en ticks (2-3 ticks = ~7-10 disparos/s por foco).")
                .defineInRange("cadenceTicks", 2, 1, 10);
        CATASTRAVIA_BURST_DURATION_SEC = b.comment("Duración de cada ciclo de Catastravia. Se repite mientras se canaliza.")
                .defineInRange("burstDurationSec", 8.0, 1.0, 30.0);
        CATASTRAVIA_SPREAD_DEG = b.comment("Cono de dispersión angular de las agujas en grados (±5-8° recomendado).")
                .defineInRange("spreadDeg", 6.5, 0.0, 25.0);
        CATASTRAVIA_NEEDLE_SPEED = b.comment("Velocidad de cada aguja en bloques/s (60-80 recomendado).")
                .defineInRange("needleSpeed", 70.0, 20.0, 140.0);
        CATASTRAVIA_NEEDLE_LIFE_SEC = b.comment("Tiempo de vida mínimo en segundos. Se amplía para alcanzar el punto seleccionado.")
                .defineInRange("needleLifeSec", 0.32, 0.10, 1.0);
        CATASTRAVIA_NEEDLE_LENGTH = b.comment("Longitud visual de cada aguja en bloques (6-10 recomendado).")
                .defineInRange("needleLength", 8.0, 2.0, 16.0);
        CATASTRAVIA_IGNORE_INVULNERABILITY = b.comment("Si es true, ignora invulnerableTime (10 ticks) en impactos de Catastravia; si es false, acumula daño por tick.")
                .define("ignoreInvulnerability", true);
        CATASTRAVIA_MAX_NEEDLES_PER_PLAYER = b.comment("Tope de agujas activas simultáneas por jugador.")
                .defineInRange("maxNeedlesPerPlayer", 40, 5, 120);
        CATASTRAVIA_MAX_NEEDLES_PER_TICK = b.comment("Tope de agujas disparadas por tick y jugador.")
                .defineInRange("maxNeedlesPerTick", 6, 1, 30);
        CATASTRAVIA_DEBUG_NEEDLES_HUD = b.comment("Depuración: muestra en pantalla el nº de agujas activas totales y por foco.")
                .define("debugNeedlesHud", false);
        CATASTRAVIA_DEBUG_FLAT_NEEDLES = b.comment("Depuración: dibuja las agujas de Catastravia en color plano.")
                .define("debugFlatNeedles", false);
        b.pop();

        b.push("doom");
        DOOM_MANA_COST = b.comment("Coste de maná enorme de Doom.")
                .defineInRange("manaCost", 280.0, 20.0, 1000.0);
        DOOM_COOLDOWN_SEC = b.comment("Cooldown opcional en segundos (0 = sin cooldown, limitado solo por maná y 1 activo).")
                .defineInRange("cooldownSec", 0.0, 0.0, 120.0);
        DOOM_FINAL_RS = b.comment("Radio de Schwarzschild final de Doom (colosal).")
                .defineInRange("finalRs", 14.5, 2.5, 28.0);
        DOOM_PULL_RADIUS = b.comment("Radio de atracción gravitatoria de Doom en bloques.")
                .defineInRange("pullRadius", 128.0, 12.0, 220.0);
        DOOM_CONSUME_RADIUS = b.comment("Radio máximo de destrucción y absorción de bloques/entidades de Doom.")
                .defineInRange("consumeRadius", 76, 12, 128);
        DOOM_SUCTION_DURATION_SEC = b.comment("Duración de la fase de succión en segundos (~12-15s).")
                .defineInRange("suctionDurationSec", 14.5, 4.0, 30.0);
        DOOM_MAX_BLOCKS_PER_TICK = b.comment("Máximo de bloques consumidos por tick (por lotes).")
                .defineInRange("maxBlocksPerTick", 4500, 10, 12000);
        DOOM_CORE_DAMAGE = b.comment("Daño continuo base en el núcleo por tick.")
                .defineInRange("coreDamage", 140.0, 2.0, 1000.0);
        DOOM_SUPERNOVA_DAMAGE = b.comment("Daño máximo de la supernova final.")
                .defineInRange("supernovaDamage", 600.0, 10.0, 2000.0);
        DOOM_SUPERNOVA_RADIUS = b.comment("Radio de la onda expansiva de la supernova.")
                .defineInRange("supernovaRadius", 128.0, 10.0, 220.0);
        DOOM_SUPERNOVA_CRATER = b.comment("Radio del cráter de la supernova (respeta mobGriefing).")
                .defineInRange("supernovaCrater", 76, 4, 96);
        DOOM_QUALITY = b.comment("Calidad de raytracing y partículas de Doom: LOW, MEDIUM o HIGH.")
                .define("quality", "HIGH");
        DOOM_RES_SCALE = b.comment("Escala de resolución para el post-proceso de Doom (0.35 a 1.0).")
                .defineInRange("resolutionScale", 1.0, 0.35, 1.0);
        DOOM_IMPACT_FRAMES_ENABLED = b.comment("Activa los Impact Frames (negativo + flash) de Doom; desactívalo por fotosensibilidad.")
                .define("impactFramesEnabled", true);
        DOOM_IMPACT_FRAME_INTENSITY = b.comment("Intensidad de los Impact Frames (0.0 a 1.0).")
                .defineInRange("impactFrameIntensity", 0.85, 0.0, 1.0);
        DOOM_DEBUG_FLAT = b.comment("Depuración: dibuja geometría de carga/formación/estelas en color plano.")
                .define("debugFlat", false);
        DOOM_DEBUG_HUD = b.comment("Depuración: muestra en pantalla origen, radio y fase actual de Doom.")
                .define("debugHud", false);
        b.pop();

        b.push("aondor");
        AONDOR_AIR_PLANE_DISTANCE = b.comment("Distancia en bloques del plano de dibujo flotante en el aire.")
                .defineInRange("airPlaneDistance", 2.0, 1.0, 4.0);
        AONDOR_MAX_STROKES = b.comment("Máximo número de trazos permitidos en un mismo plano.")
                .defineInRange("maxStrokes", 600, 64, 1024);
        AONDOR_MAX_POINTS_PER_STROKE = b.comment("Máximo número de puntos simplificados por trazo.")
                .defineInRange("maxPointsPerStroke", 256, 32, 512);
        AONDOR_RDP_EPSILON = b.comment("Tolerancia de simplificación Ramer-Douglas-Peucker en bloques.")
                .defineInRange("rdpEpsilon", 0.012, 0.002, 0.1);
        AONDOR_DISSIPATE_SEC = b.comment("Segundos de inactividad tras los cuales un trazado sin activar se disipa.")
                .defineInRange("dissipateSec", 8.0, 2.0, 60.0);
        AONDOR_REQUIRE_ELANTRIAN = b.comment("Si es true, exige la condición Elantrina (Shaod) para usar AonDor.")
                .define("requireElantrian", false);
        AONDOR_CANCEL_ON_DAMAGE = b.comment("Si es true, recibir daño mientras dibujas cancela el modo dibujo.")
                .define("cancelOnDamage", true);
        AONDOR_EASY_MODE = b.comment("Modo fácil: muestra guía fantasma opcional y no exige Línea del Abismo.")
                .define("easyMode", false);
        AONDOR_DEBUG_PLANE = b.comment("Depuración: dibuja el plano de dibujo y sus ejes U/V/Normal en el mundo.")
                .define("debugPlane", false);
        AONDOR_VISIBILITY_RADIUS = b.comment("Radio en bloques dentro del cual otros jugadores ven los trazos de AonDor.")
                .defineInRange("visibilityRadius", 32.0, 0.0, 96.0);
        AONDOR_SYNC_LIVE_STROKES = b.comment("Si es true, otros jugadores ven los trazos en vivo; si es false, solo el resultado final.")
                .define("syncLiveStrokes", true);
        AONDOR_MAX_ACTIVATIONS_PER_SEC = b.comment("Cadencia máxima de activaciones de Aon por segundo.")
                .defineInRange("maxActivationsPerSec", 2.0, 0.25, 10.0);
        AONDOR_TOLERANCE = b.comment("Tolerancia del reconocedor de Aones: STRICT, NORMAL o PERMISSIVE.")
                .define("tolerance", "NORMAL");
        AONDOR_EHE_DURATION_SEC = b.comment("Duración base de la columna de fuego de Aon Ehe en segundos.")
                .defineInRange("eheDurationSec", 4.5, 1.0, 20.0);
        AONDOR_EDO_DURATION_SEC = b.comment("Duración base de la pared de luz de Aon Edo en segundos.")
                .defineInRange("edoDurationSec", 10.0, 2.0, 60.0);
        AONDOR_ASHE_DURATION_SEC = b.comment("Duración base de la luz sin calor de Aon Ashe en segundos.")
                .defineInRange("asheDurationSec", 20.0, 3.0, 120.0);
        AONDOR_TIA_MAX_RANGE = b.comment("Distancia máxima en bloques para el teletransporte de Aon Tia.")
                .defineInRange("tiaMaxRange", 36.0, 6.0, 96.0);
        AONDOR_TIA_SAFE_CHECK = b.comment("Comprueba que el destino de Aon Tia sea seguro antes de teletransportar.")
                .define("tiaSafeCheck", true);
        AONDOR_TIA_RISK_ENABLED = b.comment("Si es true, un destino obstruido en Aon Tia aplica daño de riesgo en vez de ajustar.")
                .define("tiaRiskEnabled", false);
        AONDOR_REQUIRE_LEARNED = b.comment("Si es true, los Aones marcados con requiresLearned requieren haberlos aprendido primero.")
                .define("requireLearned", false);
        b.pop();

        SPEC = b.build();
    }

    public static float[] parseHexRgb(String hex, float defR, float defG, float defB) {
        try {
            String clean = hex.startsWith("#") ? hex.substring(1) : hex;
            if (clean.length() == 6) {
                int rgb = Integer.parseInt(clean, 16);
                return new float[]{
                        ((rgb >> 16) & 0xFF) / 255.0f,
                        ((rgb >> 8) & 0xFF) / 255.0f,
                        (rgb & 0xFF) / 255.0f
                };
            }
        } catch (NumberFormatException ignored) {
        }
        return new float[]{defR, defG, defB};
    }
}
