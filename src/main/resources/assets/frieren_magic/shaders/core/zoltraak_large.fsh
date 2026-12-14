#version 150

uniform vec4 ColorModulator;
uniform float GameTime;
uniform vec3 RimColor;
uniform float GlowIntensity;
uniform float ExpandProgress;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;
flat in vec3 viewAxis;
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
    // Evaluate the silhouette in the cross-section. An axial view would
    // otherwise turn every radial normal into a grazing angle.
    vec3 transverse = V - viewAxis * dot(V, viewAxis);
    float side = length(transverse);
    bool cap = abs(dot(N, viewAxis)) > 0.5;
    float ndotv = cap || side < 0.001 ? 1.0 : abs(dot(N, transverse)) / side;
    float fresnel = clamp(1.0 - ndotv, 0.0, 1.0);

    float t = GameTime * 1200.0;
    vec2 flowUv = vec2(texCoord0.x * 46.0 - t * 0.65, texCoord0.y * 28.0);
    float n1 = vnoise(flowUv);
    float n2 = vnoise(flowUv * 2.4 + vec2(-t * 0.45, 7.1));

    // Motas blancas finas y sutiles solo en el borde de silueta que parecen "comer" el contorno
    float edgeMask = smoothstep(0.70, 0.96, fresnel);
    float motes = smoothstep(0.64, 0.82, n1 * 0.6 + n2 * 0.4) * edgeMask;
    float fineRim = smoothstep(0.68, 0.96, fresnel) * 0.88;

    // Crestas finas concéntricas en el frente mientras el haz se expande
    float frontCrest = 0.0;
    if (ExpandProgress < 0.98) {
        float frontZone = smoothstep(0.86, 0.98, texCoord0.x);
        float rings = smoothstep(0.75, 0.96, sin((1.0 - texCoord0.x) * 85.0 - t * 1.4) * 0.5 + 0.5);
        frontCrest = frontZone * rings * edgeMask * 0.55;
    }

    // Silueta oscura con borde luminoso y crestas de expansión
    float rimAmount = clamp(fineRim + motes * 0.52 + frontCrest, 0.0, 1.0);
    vec3 col = mix(vec3(0.012, 0.009, 0.028), RimColor * clamp(GlowIntensity, 0.6, 2.0), rimAmount);

    // Long broken strands travel along the flanks, leaving the central ink untouched.
    float angle = texCoord0.y * 6.2831853;
    float lane = sin(angle * 17.0 + 0.7 * sin(angle * 5.0 + t * 1.8)
                     + sin(texCoord0.x * 17.0 - t * 4.0) * 0.8);
    float strand = smoothstep(.91, .997, lane) * smoothstep(.38, .73, n1);
    float flank = smoothstep(.15, .66, fresnel) * (1.0 - fineRim);
    col += vec3(.12,.27,1.0) * flank * (.23 + strand * 1.25 + .48 * n2);
    fragColor = vec4(col, fade) * ColorModulator;
}
