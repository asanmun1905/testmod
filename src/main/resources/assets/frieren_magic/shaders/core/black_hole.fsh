#version 150

uniform vec4 ColorModulator;
uniform float GameTime;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

// ─── Hash & Noise ────────────────────────────────────────────────
float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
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
    float amplitude = 0.5;
    for (int i = 0; i < 5; i++) {
        value += amplitude * noise(p);
        p *= 2.1;
        amplitude *= 0.5;
    }
    return value;
}

void main() {
    // Map UV to centered coordinates: (-1,-1) to (1,1)
    vec2 uv = texCoord0 * 2.0 - 1.0;
    float r = length(uv);
    float angle = atan(uv.y, uv.x);

    float time = GameTime * 400.0;

    // ─── Gravitational Lensing Distortion ────────────────────────
    // Bend UVs inward toward center, stronger near the core
    float lensStrength = 0.35 / (r + 0.15);
    vec2 lensedUv = uv + normalize(uv + 0.001) * lensStrength * 0.08;
    float lensedR = length(lensedUv);
    float lensedAngle = atan(lensedUv.y, lensedUv.x);

    // ─── Dark Sphere Core (Event Horizon) ────────────────────────
    // Smooth pure-black center with very subtle distortion
    float coreRadius = 0.28;
    float coreEdge = smoothstep(coreRadius + 0.06, coreRadius - 0.02, r);

    // ─── Event Horizon Glow Ring ─────────────────────────────────
    // Thin bright orange-amber ring right at the boundary
    float horizonDist = abs(r - coreRadius);
    float horizonGlow = exp(-horizonDist * 28.0) * 1.6;

    // Flickering energy along the horizon ring
    float horizonNoise = noise(vec2(angle * 6.0 + time * 0.3, r * 12.0));
    horizonGlow *= (0.75 + 0.5 * horizonNoise);

    // ─── Accretion Disk ──────────────────────────────────────────
    // Swirling bands of orange/gold/amber rotating around the core
    float diskAngle = lensedAngle + time * 0.08;
    float diskR = lensedR;

    // Multiple spiraling arms
    float spiral1 = fbm(vec2(diskAngle * 2.5 + diskR * 4.0 - time * 0.12, diskR * 8.0));
    float spiral2 = fbm(vec2(diskAngle * 3.7 - diskR * 3.0 + time * 0.09, diskR * 6.0 + 7.3));
    float spiralMix = spiral1 * 0.6 + spiral2 * 0.4;

    // Disk is brightest in a ring between coreRadius and ~0.6, fading outside
    float diskInner = smoothstep(coreRadius - 0.02, coreRadius + 0.12, r);
    float diskOuter = smoothstep(0.85, 0.35, r);
    float diskMask = diskInner * diskOuter;

    float accretionIntensity = spiralMix * diskMask * 1.3;

    // Hot streaks — bright filaments in the disk
    float streaks = pow(noise(vec2(diskAngle * 8.0 - time * 0.2, diskR * 15.0)), 3.0);
    accretionIntensity += streaks * diskMask * 0.6;

    // ─── Outer Purple-Dark Aura ──────────────────────────────────
    float auraNoise = fbm(vec2(angle * 3.0 + time * 0.04, r * 5.0 - time * 0.06));
    float auraFade = smoothstep(0.4, 0.95, r) * smoothstep(1.2, 0.85, r);
    float auraIntensity = auraNoise * auraFade * 0.55;

    // ─── Color Composition ───────────────────────────────────────
    // Core: pure black
    vec3 coreColor = vec3(0.0, 0.0, 0.0);

    // Event horizon glow: hot orange-amber with white-hot center
    vec3 horizonColor = mix(
        vec3(1.0, 0.55, 0.05),  // deep orange
        vec3(1.0, 0.95, 0.7),   // white-hot
        horizonGlow * 0.3
    );

    // Accretion disk: orange to gold gradient based on intensity
    vec3 diskColorCool = vec3(0.85, 0.3, 0.02);   // deep burnt orange
    vec3 diskColorHot  = vec3(1.0, 0.72, 0.15);    // bright gold
    vec3 diskColor = mix(diskColorCool, diskColorHot, spiralMix);

    // Outer aura: dark purple mist
    vec3 auraColor = vec3(0.25, 0.05, 0.35);

    // ─── Composite ───────────────────────────────────────────────
    vec3 finalColor = vec3(0.0);

    // Layer 1: Outer aura (purple mist)
    finalColor += auraColor * auraIntensity;

    // Layer 2: Accretion disk
    finalColor += diskColor * accretionIntensity;

    // Layer 3: Event horizon glow ring
    finalColor += horizonColor * horizonGlow;

    // Layer 4: Dark core overrides everything inside the event horizon
    finalColor = mix(finalColor, coreColor, coreEdge);

    // ─── Alpha ───────────────────────────────────────────────────
    // Visible where there's any effect; fade at outer edges
    float alpha = coreEdge * 0.98
                + horizonGlow * 0.9
                + accretionIntensity * 0.85
                + auraIntensity * 0.6;
    alpha = clamp(alpha, 0.0, 1.0);

    // Smooth outer edge falloff (ensures zero visible quad borders)
    alpha *= smoothstep(0.95, 0.58, r);

    alpha *= vertexColor.a;

    if (alpha < 0.01) {
        discard;
    }

    fragColor = vec4(finalColor, alpha) * ColorModulator;
}
