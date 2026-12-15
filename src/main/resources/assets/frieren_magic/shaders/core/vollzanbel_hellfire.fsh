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
    float ang = texCoord0.y * 6.2831853;
    // Coordenadas sin costura alrededor del cono 3D
    vec2 ringCoord = vec2(cos(ang), sin(ang));
    vec2 baseUv = vec2(along * 4.4 - steppedTime * 4.6 + ringCoord.y * 0.8, ringCoord.x * 2.3 + ringCoord.y * 1.7 + vertexColor.b * 4.0);

    vec2 q = vec2(
        fbm(baseUv + vec2(0.0, steppedTime * 0.45)),
        fbm(baseUv + vec2(5.2, 1.3 - steppedTime * 0.55))
    );
    float warp = fbm(baseUv + 2.35 * q - vec2(steppedTime * 2.6, 0.0));

    // Oleada de pulso viajando del foco hacia fuera (2-3 Hz, con variación orgánica ±25%)
    float wavePhase = steppedTime * PulseFreq * 6.2831853 + 0.25 * sin(steppedTime * 1.7);
    float pulseWave = 0.5 + 0.5 * sin(along * 9.5 - wavePhase);

    // Erosión por ruido hacia el extremo: cuerpo continuo de fuego que se abre en lenguas al final
    float tongueNoise = fbm(vec2(along * 2.2 - steppedTime * 3.2, ringCoord.x * 3.4 + ringCoord.y * 3.4 + vertexColor.b * 3.0));
    float endDecay = smoothstep(0.48, 1.0, along);
    float erosionField = warp * 0.68 + tongueNoise * 0.32 + pulseWave * 0.14 - endDecay * 0.72;
    float startMask = smoothstep(0.0, 0.015, along);
    if (startMask < 0.5 || erosionField < 0.08) {
        discard;
    }

    // La sombra se mantiene entre las lenguas. El brillo sólo aparece
    // en las crestas y en pequeñas brasas que viajan con el flujo.
    float heat = warp * 0.68 + tongueNoise * 0.32 + pulseWave * 0.085;
    float edge = smoothstep(0.52, 0.59, heat);
    float strand = smoothstep(0.58, 0.61, heat);
    float fade = smoothstep(0.08, 0.27, erosionField) * vertexColor.a;
    if (PassMode < 0.5) {
        bool inner = vertexColor.g > 0.85;
        vec3 smoke = mix(ShadowColorA, ShadowColorB, edge) * vec3(0.38, 0.08, 0.045);
        vec3 base = mix(CoreColor, smoke, inner ? 0.08 : 0.64);
        vec3 red = mix(BodyColorA, BodyColorB, strand) * vec3(0.78, 0.54, 0.18);
        fragColor = vec4(mix(base, red, inner ? 0.0 : edge), fade) * ColorModulator;
    } else {
        float grain = hash21(floor(baseUv * vec2(37.0, 29.0)));
        float ember = smoothstep(0.94, 0.995, grain) * smoothstep(0.30, 0.49, heat);
        float ignition = vertexColor.r * (1.0 - smoothstep(0.015, 0.32, along));
        vec3 scarlet = mix(BodyColorA, BodyColorB, strand) * vec3(0.55, 0.32, 0.08);
        vec3 hot = mix(RimColorA, RimColorB, ignition) * vec3(1.0, 0.78, 0.32);
        vec3 light = scarlet * (strand + 0.17 * edge) + hot * (0.72 * ember + ignition);
        if (light.r < 0.01) discard;
        fragColor = vec4(light * fade * clamp(GlowIntensity, 0.0, 1.45), fade) * ColorModulator;
    }
}
