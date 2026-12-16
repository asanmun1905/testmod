#version 150

uniform vec4 ColorModulator;
uniform float GameTime;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

// ── Noise primitives ──────────────────────────────────────────────────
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

// Fractal brownian motion – jagged, high-frequency lightning noise
float fbm(vec2 p, int octaves) {
    float value = 0.0;
    float amplitude = 0.5;
    float frequency = 1.0;
    for (int i = 0; i < octaves; i++) {
        value += amplitude * noise(p * frequency);
        frequency *= 2.3;
        amplitude *= 0.5;
    }
    return value;
}

void main() {
    // ── Timing ────────────────────────────────────────────────────────
    // Very fast time for electrical flicker and bolt animation
    float t       = GameTime * 800.0;
    float tSlow   = GameTime * 200.0;
    float tFlick  = GameTime * 2400.0;

    // ── Radial distance from bolt axis ────────────────────────────────
    // 0.0 = center of bolt, 1.0 = outer edge
    float r = abs(texCoord0.y - 0.5) * 2.0;

    // ── End-cap fade ──────────────────────────────────────────────────
    float endFade = smoothstep(0.0, 0.01, texCoord0.x) * (1.0 - smoothstep(0.99, 1.0, texCoord0.x));

    // ── Jagged bolt displacement ──────────────────────────────────────
    // High-frequency noise offsets the bolt centre so the edges are erratic
    float jaggedOffset1 = fbm(vec2(texCoord0.x * 18.0 - t,  3.14), 5) - 0.5;
    float jaggedOffset2 = fbm(vec2(texCoord0.x * 32.0 + t * 0.7, 7.77), 4) - 0.5;
    float jaggedOffset  = jaggedOffset1 * 0.18 + jaggedOffset2 * 0.10;

    // Displaced radial distance – makes the bolt edges jagged
    float rJag = abs((texCoord0.y - 0.5) - jaggedOffset) * 2.0;

    // ── Electrical branch noise ───────────────────────────────────────
    // Fine crackle along the bolt surface
    float crackle = fbm(vec2(texCoord0.x * 55.0 - t * 1.4, texCoord0.y * 30.0 + tSlow), 4);
    crackle = pow(crackle, 1.8);

    // ── Flicker ───────────────────────────────────────────────────────
    // Rapid random intensity variation to simulate electrical discharge
    float flicker = 0.75 + 0.25 * noise(vec2(tFlick, 0.0));
    // Occasional bright flash spikes
    float spike = step(0.92, noise(vec2(tFlick * 0.3, 5.5)));
    flicker += spike * 0.4;
    flicker = clamp(flicker, 0.0, 1.5);

    // ── Core – THICK blinding white ───────────────────────────────────
    // Core takes up ~40% of width (rJag < 0.20 is solid, smooth up to 0.25)
    float core = (1.0 - smoothstep(0.08, 0.25, rJag + crackle * 0.04));

    // ── Inner violet aura ─────────────────────────────────────────────
    // Bright violet glow around the white core
    float innerAura = exp(-rJag * 4.0) * (0.7 + 0.3 * crackle);

    // ── Outer purple bloom ────────────────────────────────────────────
    // Wide, soft deep-purple glow that "illuminates the room"
    float outerGlow = exp(-rJag * 1.6) * (0.5 + 0.5 * crackle);

    // ── Composite intensity ───────────────────────────────────────────
    float intensity = clamp(core * 1.5 + innerAura * 0.8 + outerGlow * 0.5, 0.0, 1.0);
    intensity *= flicker;

    float alpha = clamp((core + innerAura * 0.85 + outerGlow * 0.6) * endFade * flicker, 0.0, 1.0);
    alpha *= vertexColor.a;

    if (alpha < 0.005) {
        discard;
    }

    // ── Color blending ────────────────────────────────────────────────
    // Core: pure blinding white
    vec3 coreCol   = vec3(1.0, 1.0, 1.0);
    // Inner aura: bright violet
    vec3 violetCol = vec3(0.7, 0.3, 1.0);
    // Outer aura: deep purple (room illumination tint)
    vec3 purpleCol = vec3(0.4, 0.1, 0.8);

    // Blend based on radial zones
    // core dominates centre, violet mid-range, purple at edges
    float coreBlend  = (1.0 - smoothstep(0.05, 0.30, rJag));
    float innerBlend = (1.0 - smoothstep(0.15, 0.65, rJag));

    vec3 color = purpleCol;
    color = mix(color, violetCol, innerBlend);
    color = mix(color, coreCol, coreBlend);

    // Add crackle sparks as white highlights
    color += vec3(1.0) * crackle * 0.25 * innerBlend;

    // Final brightness push – lightning should feel blinding
    color *= (0.9 + intensity * 0.5);

    fragColor = vec4(color, alpha) * ColorModulator;
}
