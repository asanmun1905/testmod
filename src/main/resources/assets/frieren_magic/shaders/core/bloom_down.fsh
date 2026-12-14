#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D BeforeSpells;
uniform vec2 TexelSize;
uniform float Prefilter;
uniform float BloomThreshold;
uniform float BloomBoost;

in vec2 texCoord;
out vec4 fragColor;

float lum(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

vec3 sanitize(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return max(c, vec3(0.0));
}

vec3 tap(vec2 uv) {
    vec2 sampleUV = clamp(uv, vec2(0.001), vec2(0.999));
    if (Prefilter > 1.5) {
        // Compare identical texel centres even if the main target uses nearest filtering.
        ivec2 pixel = ivec2(sampleUV * vec2(textureSize(DiffuseSampler, 0)));
        vec3 added = max(vec3(0.0), texelFetch(DiffuseSampler, pixel, 0).rgb
                                  - texelFetch(BeforeSpells, pixel, 0).rgb);
        float strength = max(added.r, max(added.g, added.b));
        return sanitize(added * smoothstep(0.035, 0.42, strength) * BloomBoost);
    }
    vec3 c = sanitize(texture(DiffuseSampler, sampleUV).rgb);
    if (Prefilter > 0.5) {
        float l = lum(c);
        float maxC = max(c.r, max(c.g, c.b));
        float energy = max(l, maxC * 0.92);
        // Umbral configurable con tope contra sobreexposición
        float knee = smoothstep(BloomThreshold, min(1.0, BloomThreshold + 0.28), energy);
        c = min(c * knee * BloomBoost, vec3(3.0));
    }
    return sanitize(c);
}

void main() {
    vec2 uv = texCoord;
    vec2 ts = TexelSize;

    // 13-tap CoD-style downsample kernel (same architecture as RimuLib)
    vec3 a = tap(uv + ts * vec2(-2.0,  2.0));
    vec3 b = tap(uv + ts * vec2( 0.0,  2.0));
    vec3 c = tap(uv + ts * vec2( 2.0,  2.0));
    vec3 d = tap(uv + ts * vec2(-2.0,  0.0));
    vec3 e = tap(uv);
    vec3 f = tap(uv + ts * vec2( 2.0,  0.0));
    vec3 g = tap(uv + ts * vec2(-2.0, -2.0));
    vec3 h = tap(uv + ts * vec2( 0.0, -2.0));
    vec3 i = tap(uv + ts * vec2( 2.0, -2.0));
    vec3 j = tap(uv + ts * vec2(-1.0,  1.0));
    vec3 k = tap(uv + ts * vec2( 1.0,  1.0));
    vec3 l = tap(uv + ts * vec2(-1.0, -1.0));
    vec3 m = tap(uv + ts * vec2( 1.0, -1.0));

    vec3 col = e * 0.125
             + (a + c + g + i) * 0.03125
             + (b + d + f + h) * 0.0625
             + (j + k + l + m) * 0.125;

    col = clamp(sanitize(col), vec3(0.0), vec3(3.0));
    fragColor = vec4(col, 1.0);
}
