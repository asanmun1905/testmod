#version 150

uniform vec4 ColorModulator;
uniform float GameTime;
uniform float GlowIntensity;
uniform vec3 EdgeColor;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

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

void main() {
    float r = abs(texCoord0.y - 0.5) * 2.0;
    float endFade = smoothstep(0.0, 0.01, texCoord0.x) * smoothstep(1.0, 0.985, texCoord0.x);

    float flow = GameTime * 480.0;
    float pulse = 0.94 + 0.06 * sin(GameTime * 320.0);
    float n1 = noise(vec2(texCoord0.x * 26.0 - flow, texCoord0.y * 8.0));
    float n2 = noise(vec2(texCoord0.x * 58.0 - flow * 1.5, texCoord0.y * 16.0 + 3.7));
    float edgeNoise = (n1 * 0.6 + n2 * 0.4 - 0.5) * 0.14;

    // Núcleo BLANCO puro (R=G=B, sobreexpuesto >1 para bloom) + borde eléctrico solo en los filos
    float core = smoothstep(0.52, 0.22, r + edgeNoise * 0.35);
    float blueEdge = smoothstep(0.95, 0.45, r + edgeNoise) * (1.0 - core * 0.85);
    float outerFade = exp(-r * 3.1) * (0.55 + 0.35 * n2);

    float alpha = clamp((core * 1.15 + blueEdge * 0.78 + outerFade * 0.35) * endFade, 0.0, 1.0) * vertexColor.a;
    if (alpha < 0.01) {
        discard;
    }

    vec3 pureWhite = vec3(1.0, 1.0, 1.0) * max(1.0, GlowIntensity) * pulse;
    vec3 edgeRgb = EdgeColor * (0.78 + 0.28 * n1) * pulse;
    vec3 finalRgb = mix(edgeRgb, pureWhite, clamp(core * 1.35, 0.0, 1.0));

    // ADDITIVE_TRANSPARENCY usa blend (ONE, ONE): premultiplicar RGB por alpha para que el borde se desvanezca suave
    fragColor = vec4(finalRgb * alpha, alpha) * ColorModulator;
}
