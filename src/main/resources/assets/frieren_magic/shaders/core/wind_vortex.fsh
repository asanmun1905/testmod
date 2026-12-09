#version 150

uniform vec4 ColorModulator;
uniform float GameTime;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
        mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x),
        f.y
    );
}

void main() {
    // texCoord0.x = alrededor del cilindro [0..1], texCoord0.y = altura [0..1]
    float verticalFade = smoothstep(0.0, 0.08, texCoord0.y) * smoothstep(1.0, 0.84, texCoord0.y);

    // Animación escalonada (~12 fps) con vetas diagonales cel-shaded como en el anime
    float steppedTime = floor((GameTime * 1200.0) * 12.0) / 12.0;
    float swirlU = texCoord0.x * 7.0 - texCoord0.y * 11.0 - steppedTime * 5.5;
    float swirlV = texCoord0.y * 5.0 - steppedTime * 3.8;

    float n1 = noise(vec2(swirlU, swirlV));
    float n2 = noise(vec2(swirlU * 1.9 + 4.3, swirlV * 1.7 - 2.1));
    float streak = n1 * 0.65 + n2 * 0.35;

    // Bandas cel marcadas (sombra / cuerpo / filo iluminado)
    float bodyMask = smoothstep(0.28, 0.36, streak);
    if (bodyMask < 0.05) discard;

    float highlightMask = smoothstep(0.62, 0.68, streak);
    float shadowMask = smoothstep(0.48, 0.40, streak);

    vec3 baseCol = vertexColor.rgb;
    // Detecta si es modo fuego (Daosdorg) cuando el rojo domina claramente al azul
    bool fireMode = (baseCol.r > baseCol.b + 0.22);

    vec3 shadowCol = fireMode ? vec3(0.45, 0.06, 0.02) : baseCol * 0.56;
    vec3 brightCol = fireMode ? vec3(1.00, 0.82, 0.28) : mix(baseCol, vec3(0.86, 0.83, 0.78), 0.35);

    vec3 col = mix(baseCol, shadowCol, shadowMask);
    col = mix(col, brightCol, highlightMask);

    float alpha = verticalFade * bodyMask * (0.72 + 0.28 * highlightMask) * vertexColor.a;
    if (alpha < 0.02) discard;

    fragColor = vec4(col, alpha) * ColorModulator;
}
