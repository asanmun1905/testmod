#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float GameTime;
uniform float StepFps;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;
in vec3 viewNormal;

out vec4 fragColor;

void main() {
    float fade = vertexColor.a;
    if (fade <= 0.01) discard;

    float fps = max(StepFps, 1.0);
    float steppedTime = floor((GameTime * 1200.0) * fps) / fps;

    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.08) discard;

    vec3 N = normalize(viewNormal);
    vec3 V = normalize(-viewPos);
    float fresnel = clamp(1.0 - abs(dot(N, V)), 0.0, 1.0);

    // Bandas cel cian (#8fd8e8) y borde blanco (#ffffff)
    float edgeBand = smoothstep(0.35, 0.55, tex.a);
    float rim = smoothstep(0.55, 0.85, fresnel);
    float pulse = 0.82 + 0.18 * sin(steppedTime * 16.0);

    vec3 cyan = vec3(0.561, 0.847, 0.910); // #8fd8e8
    vec3 white = vec3(1.0, 1.0, 1.0);
    vec3 col = mix(cyan, white, clamp(rim * 0.85 + edgeBand * 0.45, 0.0, 1.0)) * pulse;

    float outAlpha = clamp(tex.a * (0.45 + 0.55 * rim + 0.30 * edgeBand) * fade, 0.0, 1.0);
    fragColor = vec4(col, outAlpha) * ColorModulator;
}
