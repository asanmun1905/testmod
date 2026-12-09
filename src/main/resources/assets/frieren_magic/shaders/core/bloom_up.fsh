#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 TexelSize;
uniform float BloomIntensity;

in vec2 texCoord;
out vec4 fragColor;

vec3 safeTap(vec2 uv) {
    vec3 c = texture(DiffuseSampler, clamp(uv, vec2(0.001), vec2(0.999))).rgb;
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return max(c, vec3(0.0));
}

void main() {
    vec2 uv = texCoord;
    vec2 ts = TexelSize * 1.35;

    // 9-tap tent filter upsample (same architecture as RimuLib)
    vec3 s = safeTap(uv) * 4.0;
    s += (safeTap(uv + ts * vec2(-1.0,  0.0))
        + safeTap(uv + ts * vec2( 1.0,  0.0))
        + safeTap(uv + ts * vec2( 0.0, -1.0))
        + safeTap(uv + ts * vec2( 0.0,  1.0))) * 2.0;
    s += safeTap(uv + ts * vec2(-1.0, -1.0))
       + safeTap(uv + ts * vec2( 1.0, -1.0))
       + safeTap(uv + ts * vec2(-1.0,  1.0))
       + safeTap(uv + ts * vec2( 1.0,  1.0));

    vec3 col = clamp((s / 16.0) * max(BloomIntensity, 0.0), vec3(0.0), vec3(3.0));
    if (any(isnan(col)) || any(isinf(col))) col = vec3(0.0);
    fragColor = vec4(col, 1.0);
}
