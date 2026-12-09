#version 150

uniform vec4 ColorModulator;
uniform float GameTime;
uniform vec3 RimColor;
uniform float GlowIntensity;
uniform float ExpandProgress;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;
in vec3 viewNormal;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(234.34, 435.345));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

float vnoise(vec2 p) {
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
    float fade = vertexColor.a;
    if (fade <= 0.01) {
        discard;
    }

    vec3 N = normalize(viewNormal);
    vec3 V = normalize(-viewPos);
    float ndotv = abs(dot(N, V));
    float fresnel = clamp(1.0 - ndotv, 0.0, 1.0);

    float t = GameTime * 1200.0;
    vec2 flowUv = vec2(texCoord0.x * 46.0 - t * 0.65, texCoord0.y * 28.0);
    float n1 = vnoise(flowUv);
    float n2 = vnoise(flowUv * 2.4 + vec2(-t * 0.45, 7.1));

    // Motas blancas finas y sutiles solo en el borde de silueta que parecen "comer" el contorno
    float edgeMask = smoothstep(0.70, 0.96, fresnel);
    float motes = smoothstep(0.64, 0.82, n1 * 0.6 + n2 * 0.4) * edgeMask;
    float fineRim = smoothstep(0.90, 0.99, fresnel) * 0.30;

    // Crestas finas concéntricas en el frente mientras el haz se expande
    float frontCrest = 0.0;
    if (ExpandProgress < 0.98) {
        float frontZone = smoothstep(0.86, 0.98, texCoord0.x);
        float rings = smoothstep(0.75, 0.96, sin((1.0 - texCoord0.x) * 85.0 - t * 1.4) * 0.5 + 0.5);
        frontCrest = frontZone * rings * 0.75;
    }

    // Cuerpo negro absoluto (#000000) opaco sin iluminación ni glow; solo motas/crestas emiten luz blanca
    float rimAmount = clamp(fineRim + motes * 0.85 + frontCrest, 0.0, 1.0);
    vec3 col = mix(vec3(0.0), RimColor * clamp(GlowIntensity, 0.6, 2.0), rimAmount);

    float tipFade = smoothstep(1.0, 0.97, texCoord0.x);
    fragColor = vec4(col, fade * tipFade) * ColorModulator;
}
