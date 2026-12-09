#version 150

uniform vec4 ColorModulator;
uniform float GameTime;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // ── Band radial distance: 0 at center, 1 at edge ──
    float r = abs(texCoord0.y - 0.5) * 2.0;

    // ── Smooth luminous core ──
    // Bright inner core with exponential falloff — no hard edges
    float core = exp(-r * r * 8.0);           // Gaussian-ish bright center
    float innerGlow = exp(-r * 3.5);          // Wider warm glow
    float outerGlow = exp(-r * 1.8);          // Soft bloom halo

    // ── Gentle pulsing animation (slow, breathing-like) ──
    float pulse = 0.85 + 0.15 * sin(GameTime * 180.0);             // Slow heartbeat
    float pulse2 = 0.90 + 0.10 * sin(GameTime * 260.0 + 1.5);     // Secondary subtle pulse

    // ── Energy flow along the band (texCoord0.x = position along band path) ──
    float flowSpeed = GameTime * 120.0;
    float flow1 = sin(texCoord0.x * 12.0 - flowSpeed) * 0.5 + 0.5;
    float flow2 = sin(texCoord0.x * 20.0 - flowSpeed * 1.4 + 2.0) * 0.5 + 0.5;
    float flowEnergy = 0.80 + 0.20 * (flow1 * 0.6 + flow2 * 0.4);

    // ── Composite intensity ──
    float intensity = clamp(
        core * 1.4 * pulse +
        innerGlow * 0.7 * pulse2 +
        outerGlow * 0.35 * flowEnergy,
        0.0, 1.0
    );

    // ── Alpha with soft edges ──
    float alpha = clamp(
        (core * 1.1 + innerGlow * 0.65 + outerGlow * 0.30) * pulse,
        0.0, 1.0
    ) * vertexColor.a;

    if (alpha < 0.01) {
        discard;
    }

    // ── Color: warm gold base → white-hot center ──
    // Rich gold: (1.0, 0.85, 0.3)
    vec3 goldColor = vec3(1.0, 0.85, 0.3) * vertexColor.rgb;
    // Bright warm white for the core
    vec3 whiteHot = vec3(1.0, 0.97, 0.90);

    // Blend from gold outer glow → white-hot at the very center
    float whiteness = clamp(core * 1.2 + intensity * 0.3, 0.0, 1.0);
    vec3 finalRgb = mix(goldColor, whiteHot, whiteness);

    // Boost saturation of the gold in the mid-range (between core and edge)
    float midBand = smoothstep(0.0, 0.4, r) * smoothstep(0.9, 0.5, r);
    finalRgb += vec3(0.15, 0.08, 0.0) * midBand * flowEnergy;

    fragColor = vec4(finalRgb, alpha) * ColorModulator;
}
