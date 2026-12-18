#version 150

uniform vec4 ColorModulator;
uniform float GameTime;
uniform float StepFps;
uniform float PassMode;      // 0.0 = Pasada A (núcleo oscuro + sombra violeta, sin glow), 1.0 = Pasada B (rojo intenso + filos + chispas)
uniform float GlowIntensity;
uniform float PulseFreq;

uniform vec3 CoreColor;      // #0a0005
uniform vec3 ShadowColorA;   // #2a1f8f
uniform vec3 ShadowColorB;   // #5a2d9c
uniform vec3 BodyColorA;     // #d4001a
uniform vec3 BodyColorB;     // #ff2a3a
uniform vec3 RimColorA;      // #ff9aa8
uniform vec3 RimColorB;      // #ffffff

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float value = 0.0;
    float amp = 0.5;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        value += amp * noise(p);
        p = rot * p * 2.05;
        amp *= 0.5;
    }
    return value;
}

void main() {
    // Tiempo escalonado "en unos" (~12 fps)
    float fps = max(StepFps, 1.0);
    float seconds = GameTime * 1200.0;
    float steppedTime = floor(seconds * fps) / fps;

    // Modo chispa / línea de velocidad blanca (vertexColor.r > 0.95 && vertexColor.b > 0.95)
    bool isSpark = (vertexColor.r > 0.95 && vertexColor.b > 0.95);
    if (isSpark) {
        if (PassMode < 0.5) {
            discard;
        }
        float along = texCoord0.x;
        float across = abs(texCoord0.y - 0.5) * 2.0;
        float taper = sin(along * 3.14159265);
        float sharpLine = 1.0 - smoothstep(taper * 0.42, max(taper, 0.0001), across);
        if (sharpLine < 0.15) discard;
        vec3 sparkCol = mix(RimColorA, RimColorB, smoothstep(0.35, 0.85, sharpLine)) * GlowIntensity * 1.4;
        fragColor = vec4(sparkCol, sharpLine * vertexColor.a) * ColorModulator;
        return;
    }

    float along = texCoord0.x;
    float seed = vertexColor.b * 17.0;
    float across = texCoord0.y * 2.0 - 1.0;
    float clock = steppedTime * PulseFreq;
    vec2 uv = vec2(along * 5.2 - clock * 1.65, across * 1.8 + seed);
    float warp = fbm(uv + vec2(seed, 0.3 * clock));
    float flow = across + (warp - .5) * .68 + .16 * sin(uv.x * 2.0 + seed);
    float field = abs(flow) + .27 * smoothstep(.60,1.0,along);
    float tooth = noise(uv * vec2(5.0, 9.0));
    float edge = .93 - .19 * tooth + .06 * sin(uv.x * 4.0);
    if (field > edge) discard;

    float ignition = vertexColor.r * (1.0 - smoothstep(.02,.31,along));
    float cut = smoothstep(.43,.48,warp + .22 * flow);
    float flick = smoothstep(.48,.52,warp + .13 * sin(seed + along * 8.0));
    float rim = smoothstep(edge - .105, edge - .03, field);
    float veins = smoothstep(.74,.82,tooth) * rim;
    float dark = vertexColor.g > .85 ? 1.0 : step(.49, fract(seed * .61));
    float crimson = mix(flick, .09 * flick, dark);
    float fade = vertexColor.a * (1.0 - smoothstep(.88,1.0,along));
    // Coverage falls continuously toward the ragged flame edge, even
    // where several sheets overlap. Keep the densest part at the core.
    float density = 1. - smoothstep(.27, 1., field / edge);
    fade *= (.23 + .77*density) * (vertexColor.g > .85 ? 1. : .89);
    if (fade < .045) discard;
    float hot = smoothstep(.70,.86,tooth) * smoothstep(.42,.64,warp) * smoothstep(.23,.66,field);
    if (PassMode < .5) {
        vec3 violet = mix(ShadowColorA, ShadowColorB, cut) * vec3(.55,.35,.74);
        vec3 ink = mix(CoreColor, violet, cut * .86);
        vec3 red = mix(BodyColorA, BodyColorB, cut) * vec3(.94,.28,.59);
        vec3 flame = mix(ink, red, crimson);
        flame = mix(flame, BodyColorB * vec3(.85,.45,.68), rim * (.25 + .60 * flick));
        flame = mix(flame, RimColorB, hot);
        fragColor = vec4(mix(flame, vec3(1,.82,.39), ignition), fade) * ColorModulator;
    } else {
        vec3 light = BodyColorA * (.085 * crimson + .14 * rim * flick)
                   + mix(RimColorA, RimColorB, tooth) * (.58 * veins + ignition + .14 * hot);
        if (light.r < .01) discard;
        fragColor = vec4(light * fade * clamp(GlowIntensity, 0.0, 1.35), fade) * ColorModulator;
    }
}
