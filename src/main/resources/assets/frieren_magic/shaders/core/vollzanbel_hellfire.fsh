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
        float sharpLine = smoothstep(taper, taper * 0.42, across);
        if (sharpLine < 0.15) discard;
        vec3 sparkCol = mix(RimColorA, RimColorB, smoothstep(0.35, 0.85, sharpLine)) * GlowIntensity * 1.4;
        fragColor = vec4(sparkCol, sharpLine * vertexColor.a) * ColorModulator;
        return;
    }

    float along = texCoord0.x;
    float ang = texCoord0.y * 6.2831853;
    // Coordenadas sin costura alrededor del cono 3D
    vec2 ringCoord = vec2(cos(ang), sin(ang));
    vec2 baseUv = vec2(along * 4.4 - steppedTime * 4.6, ringCoord.x * 1.9 + ringCoord.y * 1.9 + vertexColor.b * 4.0);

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

    // Capa interior (vertexColor.g > 0.85) = núcleo casi negro; capa exterior = huecos violeta + cuerpo rojo
    bool isInnerCore = (vertexColor.g > 0.85);
    float layerBias = isInnerCore ? -0.22 : 0.16;
    float heat = clamp(warp * 0.78 + along * 0.14 + pulseWave * 0.18 + layerBias, 0.0, 1.25);

    // Cuantización en 4 bandas cel con smoothstep estrecho
    float bShadow = smoothstep(0.30, 0.33, heat);
    float bBody   = smoothstep(0.45, 0.48, heat);
    float bRim    = smoothstep(0.965, 0.985, heat);

    if (PassMode < 0.5) {
        // ─── PASADA A: Núcleo casi negro (#0a0005) + huecos violeta (#2a1f8f -> #5a2d9c), sin glow ───
        if (!isInnerCore && bBody > 0.75) {
            discard;
        }
        if (isInnerCore) {
            // El núcleo interior es casi negro para que al sumar el rojo encima NO se vuelva rosa/magenta
            float coreRim = smoothstep(0.42, 0.48, heat);
            vec3 col = mix(CoreColor, ShadowColorA * 0.55, coreRim * 0.35);
            fragColor = vec4(col, vertexColor.a) * ColorModulator;
        } else {
            float shadowShade = smoothstep(0.32, 0.45, heat);
            vec3 shadowCol = mix(ShadowColorA, ShadowColorB, shadowShade);
            vec3 col = mix(CoreColor, shadowCol, bShadow);
            fragColor = vec4(col, vertexColor.a) * ColorModulator;
        }
    } else {
        // ─── PASADA B: Cuerpo rojo carmesí (#d4001a -> #ff2a3a) + filo fino (#ff9aa8 -> #fff), aditivo ───
        if (isInnerCore || bBody < 0.08) {
            discard;
        }
        float bodyShade = smoothstep(0.46, 0.82, heat);
        vec3 bodyCol = mix(BodyColorA, BodyColorB, bodyShade) * (0.48 + 0.68 * pulseWave);
        // Evitar componente azul excesiva para mantener carmesí puro (345°-5°) sin virar a magenta ni naranja
        bodyCol.b *= 0.40;

        float rimShade = smoothstep(0.965, 1.0, heat);
        vec3 rimCol = mix(RimColorA, RimColorB, rimShade);

        vec3 col = mix(bodyCol, rimCol * 1.05, bRim);
        col *= clamp(GlowIntensity, 0.6, 1.45) * (0.55 + 0.65 * pulseWave);
        float tipAlpha = smoothstep(0.08, 0.34, erosionField);
        fragColor = vec4(col * tipAlpha, vertexColor.a * tipAlpha) * ColorModulator;
    }
}
