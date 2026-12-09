#version 150

uniform sampler2D DiffuseSampler;
uniform float ImpactFrac;
uniform float Intensity;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec3 scene = max(texture(DiffuseSampler, clamp(texCoord, vec2(0.001), vec2(0.999))).rgb, vec3(0.0));
    float lum = dot(scene, vec3(0.2126, 0.7152, 0.0722));

    // Alternancia de fotogramas de impacto a ~12fps: negativo cian/crema, silueta roja/negra y flash blanco
    int frameIdx = int(floor(ImpactFrac * 5.99));
    vec3 inverted = vec3(1.0) - scene;
    vec3 cyan = vec3(0.118, 0.941, 0.816);
    vec3 beige = vec3(1.0, 0.953, 0.839);
    vec3 crimson = vec3(1.0, 0.039, 0.118);

    float bw = smoothstep(0.32, 0.68, 1.0 - lum);
    vec3 impactCol = mix(inverted * cyan * 1.15, beige, bw * 0.65);

    if (frameIdx == 1 || frameIdx == 3) {
        // Silueta de alto contraste negro/crema/rojo
        float hard = step(0.46, lum);
        impactCol = mix(vec3(0.02, 0.0, 0.01), mix(crimson, beige, hard), step(0.28, lum));
    } else if (frameIdx == 0) {
        impactCol = mix(impactCol, vec3(1.0), 0.72);
    }

    float mixAmt = clamp(Intensity * (1.0 - ImpactFrac * 0.30), 0.0, 1.0);
    fragColor = vec4(mix(scene, impactCol, mixAmt), 1.0);
}
