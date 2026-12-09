#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform mat4 InvProj;
uniform mat4 InvView;
uniform vec4 StartPos;   // xyz = camera-relative start, w = unused
uniform vec4 EndPos;     // xyz = camera-relative end, w = unused
uniform vec4 BeamParams; // x = type (1=Zoltraak, 2=Judradjim, 3=Vollzanbel), y = fade, z = radius, w = seed
uniform float GameTime;

in vec2 texCoord;
out vec4 fragColor;

#define PI 3.14159265
#define TAU 6.28318531

float saturate(float x) { return clamp(x, 0.0, 1.0); }

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash13(vec3 p3) {
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    float a = mix(mix(hash13(i), hash13(i + vec3(1, 0, 0)), u.x),
                  mix(hash13(i + vec3(0, 1, 0)), hash13(i + vec3(1, 1, 0)), u.x), u.y);
    float b = mix(mix(hash13(i + vec3(0, 0, 1)), hash13(i + vec3(1, 0, 1)), u.x),
                  mix(hash13(i + vec3(0, 1, 1)), hash13(i + vec3(1, 1, 1)), u.x), u.y);
    return mix(a, b, u.z);
}

vec3 unproject(vec2 uv, float depth) {
    vec4 v = InvProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    v.xyz /= v.w;
    return (InvView * vec4(v.xyz, 1.0)).xyz;
}

vec3 viewDir(vec2 uv) {
    return normalize(unproject(uv, 1.0) - unproject(uv, 0.0));
}

float halo(float d, float w) {
    return (w * w) / (d * d + w * w);
}

// Distance from ray (ro=0, rd) to 3D segment (a, b), outputting tRay and segment parameter s in [0,1]
float raySegmentDist(vec3 rd, vec3 a, vec3 b, out float tRay, out float sOut) {
    vec3 ba = b - a;
    vec3 oa = -a;
    float baba = dot(ba, ba);
    float bard = dot(ba, rd);
    float baoa = dot(ba, oa);
    float rdoa = dot(rd, oa);
    float denom = baba - bard * bard;
    float s = denom > 1e-6 ? saturate((baoa - bard * rdoa) / denom) : 0.0;
    vec3 q = a + ba * s;
    tRay = max(dot(q, rd), 0.0);
    sOut = s;
    return length(rd * tRay - q);
}

float rayPointDist(vec3 rd, vec3 p, out float t) {
    t = max(dot(p, rd), 0.0);
    return length(rd * t - p);
}

void main() {
    vec3 baseScene = texture(DiffuseSampler, texCoord).rgb;
    float fade = saturate(BeamParams.y);
    if (fade <= 0.005) {
        fragColor = vec4(baseScene, 1.0);
        return;
    }

    float depth = texture(DepthSampler, texCoord).r;
    vec3 rd = viewDir(texCoord);
    vec3 ro = unproject(texCoord, 0.0);
    float sceneT = (depth >= 0.99999) ? 1e6 : length(unproject(texCoord, depth) - ro);

    vec3 a = StartPos.xyz;
    vec3 b = EndPos.xyz;
    vec3 ab = b - a;
    float len = max(length(ab), 0.1);
    vec3 fwd = ab / len;

    vec3 worldUp = abs(fwd.y) > 0.95 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
    vec3 right = normalize(cross(fwd, worldUp));
    vec3 up = cross(right, fwd);

    float tRay, s;
    float d = raySegmentDist(rd, a, b, tRay, s);
    float occluded = (tRay > sceneT + 0.35) ? 0.0 : 1.0;

    float time = GameTime * 320.0;
    int beamType = int(BeamParams.x + 0.5);
    vec3 addCol = vec3(0.0);

    if (beamType == 1) {
        // ─── 1. ZOLTRAAK: Blinding white-cyan plasma laser + shock rings + impact flare ───
        float along = s * len;
        float core = exp(-(d * d) / (0.11 * 0.11)) * 2.2;
        float inner = halo(d, 0.24) * 1.15;
        float outer = halo(d, 0.65) * 0.45;

        // Traveling plasma shock rings along the beam
        float ringWave = 0.06 / max(abs(fract(along * 0.35 - time * 0.04) - 0.5), 0.03);
        float rings = exp(-d * 2.2) * clamp(ringWave * 0.25, 0.0, 1.2);

        vec3 zCol = vec3(1.0, 1.0, 1.0) * core
                  + vec3(0.28, 0.85, 1.0) * (inner + rings)
                  + vec3(0.10, 0.50, 0.95) * outer;

        // Impact starburst at EndPos
        float tEnd;
        float dEnd = rayPointDist(rd, b, tEnd);
        if (tEnd < sceneT + 0.6) {
            float flare = exp(-dEnd * dEnd * 2.8) * 2.4 + halo(dEnd, 0.55) * 0.9;
            zCol += mix(vec3(0.35, 0.9, 1.0), vec3(1.0), exp(-dEnd * 3.0)) * flare;
        }

        addCol = zCol * occluded;
    } else if (beamType == 2) {
        // ─── 2. JUDRADJIM: White-blue central lance + jagged purple lightning arcs illuminating scene ───
        float along = s * len;
        // Central focused lance
        float lance = exp(-(d * d) / (0.09 * 0.09)) * 2.1 + halo(d, 0.20) * 0.95;
        addCol += (vec3(0.85, 0.95, 1.0) * lance + vec3(0.45, 0.25, 1.0) * halo(d, 0.55) * 0.45) * occluded;

        // 4 analytical jagged lightning bolts snapping around the beam
        float seed = BeamParams.w;
        float flicker = floor(time * 0.08);
        for (int i = 0; i < 4; i++) {
            float fi = float(i);
            float segCount = 7.0;
            float segIdx = floor(s * segCount);
            float segFrac = fract(s * segCount);

            // Deterministic zigzag offsets at segment endpoints
            float h0a = hash11(segIdx + fi * 13.7 + seed + flicker * 0.17) * 2.0 - 1.0;
            float h0b = hash11(segIdx + 100.0 + fi * 19.3 + seed + flicker * 0.17) * 2.0 - 1.0;
            float h1a = hash11(segIdx + 1.0 + fi * 13.7 + seed + flicker * 0.17) * 2.0 - 1.0;
            float h1b = hash11(segIdx + 101.0 + fi * 19.3 + seed + flicker * 0.17) * 2.0 - 1.0;

            float env0 = sin(clamp(segIdx / segCount, 0.0, 1.0) * PI);
            float env1 = sin(clamp((segIdx + 1.0) / segCount, 0.0, 1.0) * PI);
            float amp = (0.75 + fi * 0.45);

            vec3 p0 = mix(a, b, segIdx / segCount) + (right * h0a + up * h0b) * amp * env0;
            vec3 p1 = mix(a, b, (segIdx + 1.0) / segCount) + (right * h1a + up * h1b) * amp * env1;

            float tArc, sArc;
            float dArc = raySegmentDist(rd, p0, p1, tArc, sArc);
            if (tArc < sceneT + 0.5) {
                float arcCore = exp(-(dArc * dArc) / (0.045 * 0.045)) * 2.4;
                float arcGlow = halo(dArc, 0.14) * 1.15;
                addCol += vec3(1.0, 0.95, 1.0) * arcCore + vec3(0.68, 0.22, 1.0) * arcGlow;
            }
        }

        // Bright impact sphere & ambient purple cave/ground illumination
        float tEnd;
        float dEnd = rayPointDist(rd, b, tEnd);
        if (tEnd < sceneT + 0.8) {
            addCol += vec3(0.75, 0.92, 1.0) * exp(-dEnd * dEnd * 2.2) * 2.5
                    + vec3(0.55, 0.20, 1.0) * halo(dEnd, 1.2) * 0.65;
        }
        // Subtle purple room illumination near the bolt
        addCol += vec3(0.32, 0.08, 0.55) * exp(-d * 0.35) * 0.28 * occluded;
    } else if (beamType == 3) {
        // ─── 3. VOLLZANBEL: Massive deep crimson-red hellfire torrent + fiery casting ring ───
        float coneR = mix(0.45, 5.8, s);
        float turb1 = vnoise3(vec3(rd * 3.8 + fwd * (s * 5.0 - time * 0.045)));
        float turb2 = vnoise3(vec3(rd * 8.5 - fwd * (s * 9.0 - time * 0.08)));
        float turb = turb1 * 0.65 + turb2 * 0.35;
        float dCone = max(0.0, d - coneR * (0.62 + 0.52 * turb));

        float coreFlame = exp(-(d * d) / max(0.18, coneR * coneR * 0.24)) * (0.75 + 0.55 * turb);
        float outerFlame = exp(-dCone * 1.15) * (0.70 + 0.70 * turb);

        // Deep dark blood-red / crimson base transitioning to fierce dark orange-red (matching the GIF)
        vec3 fireCol = vec3(0.42, 0.012, 0.005) * outerFlame * 1.65
                     + vec3(0.88, 0.14, 0.01) * pow(outerFlame, 1.35) * 1.35
                     + vec3(1.0, 0.48, 0.06) * coreFlame * 1.45;

        // Fiery crimson-orange ring at StartPos
        float tStart;
        float dStart = rayPointDist(rd, a, tStart);
        if (tStart < sceneT + 0.5) {
            float ring = exp(-abs(dStart - 1.05) * 6.5) * 1.5 + exp(-dStart * dStart * 3.5) * 1.4;
            fireCol += vec3(0.95, 0.24, 0.02) * ring;
        }

        addCol = fireCol * occluded;
    }

    vec3 finalRgb = baseScene + addCol * fade;
    fragColor = vec4(finalRgb, 1.0);
}
