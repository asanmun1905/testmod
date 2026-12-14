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
    float x = texCoord0.x;
    float endFade = smoothstep(0.0, 0.006, x) * (1.0 - smoothstep(0.987, 1.0, x));
    float seconds = GameTime * 1200.0;
    float ripple = noise(vec2(x * 31.0 - seconds * 7.0, texCoord0.y * 6.0));
    float thread = noise(vec2(x * 14.0 - seconds * 9.0, texCoord0.y * 13.0));
    float edge = r + (ripple - 0.5) * 0.08;
    float aa = clamp(fwidth(r) * 0.5, 0.012, 0.18);
    float core = 1.0 - smoothstep(0.22 - aa, 0.24 + aa, edge);
    float fringe = 1.0 - smoothstep(0.26, 0.46 + aa, edge);
    float halo = (1.0 - smoothstep(0.25, 1.0, r)) * 0.22;
    float glint = smoothstep(0.66, 0.91, thread) * (1.0 - smoothstep(0.0, 0.09 + aa, abs(edge - 0.53)));
    float alpha = min(1.0, core + 0.54 * fringe + halo + 0.42 * glint) * endFade * vertexColor.a;
    vec3 pearl = mix(EdgeColor, vec3(0.83, 0.81, 1.0), 0.36 + 0.18 * ripple);
    vec3 rgb = mix(pearl, vec3(1.0) * GlowIntensity, core);
    fragColor = vec4(rgb * alpha, alpha) * ColorModulator;
}
