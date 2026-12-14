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
    float grain = hash21(floor(gl_FragCoord.xy) + mod(floor(seconds * 18.0), 251.0));
    edge += (grain - .5) * .19 * smoothstep(.16,.33,r);
    float aa = clamp(fwidth(r) * 0.5, 0.012, 0.18);
    float core = 1.0 - smoothstep(.255 - aa, .29 + aa, edge);
    float rim = 1.0 - smoothstep(.33, .50 + aa, edge);
    float halo = exp(-4.3 * max(0.0, r - .34)) * (1.0 - smoothstep(.74, 1.0, r));
    float stream = .54 + .08 * sin(x * 19.0 - seconds * 6.0) + .09 * (thread - .5);
    float arc = (1.0 - smoothstep(0.0, .045 + aa, abs(r - stream))) * smoothstep(.35,.76,thread);
    vec3 cyan = mix(EdgeColor, vec3(.15,.64,1.0), .46);
    vec3 light = cyan * (.30 * halo + .66 * rim) + vec3(.59,.83,1.0) * arc;
    light += vec3(.62,.78,.95) * step(.84,grain) * smoothstep(.32,.43,r) * (1.0 - smoothstep(.46,.71,r));
    light = mix(light, vec3(1.0, .99, 1.0), core);
    fragColor = vec4(light * GlowIntensity * vertexColor.a * endFade, 1.0) * ColorModulator;
}
