#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform mat4 InvProj;
uniform mat4 InvView;
uniform mat4 ViewProj;
uniform vec4 HolePos;     // xyz = camera-relative center, w = Schwarzschild radius Rs
uniform vec4 HoleNormal;  // xyz = disk normal, w = intensity/fade (0..1)
uniform float Supernova;  // 0.0 = black hole, 0.0..1.0 = supernova explosion progress
uniform float GameTime;
uniform float DoomMode;
uniform vec3 InnerColor;
uniform vec3 OuterColor;
uniform float GlowIntensity;
uniform float MaxSteps;

in vec2 texCoord;
out vec4 fragColor;

#define PI 3.14159265
#define TAU 6.28318531

float saturate(float x) { return clamp(x, 0.0, 1.0); }
float sqr(float x) { return x * x; }

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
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

void buildBasis(vec3 n, out vec3 ax, out vec3 ay) {
    vec3 up = abs(n.y) > 0.95 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
    ax = normalize(cross(up, n));
    ay = cross(n, ax);
}

// Physical accretion disk color (normal black_hole vs Doom cream #fff3d6 -> red #ff0a1e)
vec3 diskColour(float t) {
    if (DoomMode > 0.5) {
        vec3 deep = OuterColor * 0.55;
        vec3 mid = OuterColor;
        vec3 c = mix(deep, mid, smoothstep(0.18, 0.62, t));
        return mix(c, InnerColor, smoothstep(0.62, 1.35, t));
    }
    vec3 c = mix(vec3(0.95, 0.06, 0.005), vec3(1.0, 0.28, 0.02), smoothstep(0.25, 0.65, t));
    c = mix(c, vec3(1.0, 0.65, 0.12), smoothstep(0.60, 1.05, t));
    return mix(c, vec3(1.0, 0.95, 0.78), smoothstep(1.05, 1.65, t));
}

float diskTexture(float r, float phi, float spin) {
    float omega = 4.6 / (r * sqrt(max(r, 0.5)));
    float a = phi - omega * spin;
    vec2 qa = vec2(cos(a), sin(a)) * r;

    float warp = (vnoise3(vec3(qa * 0.55, r * 0.5 + spin * 0.15)) - 0.5) * 1.15
               + (vnoise3(vec3(qa * 1.6, r * 1.3 - spin * 0.1)) - 0.5) * 0.55;
    float u = r + warp;

    float lines = 0.0;
    float amp = 1.0;
    float m = 3.0;
    float total = 0.0;
    for (int o = 0; o < 4; o++) {
        float n = vnoise3(vec3(qa * (m / 8.5), u * m + float(o) * 11.3));
        float ridge = 1.0 - abs(2.0 * n - 1.0);
        lines += amp * pow(ridge, 5.0);
        total += amp;
        amp *= 0.75;
        m *= 1.9;
    }
    lines /= total;

    float body = vnoise3(vec3(qa * 0.55, u * 1.1)) * 0.6 + vnoise3(vec3(qa * 1.5, u * 2.8)) * 0.4;
    float rings = 0.78 + 0.45 * pow(0.5 + 0.5 * sin(r * 16.0 + body * 8.0), 6.0);
    return (0.25 + 1.85 * saturate((body - 0.32) / 0.35)) * (0.45 + lines * 2.2) * rings;
}

vec3 diskEmit(vec3 x, vec3 dir, vec3 hn, vec3 ax, vec3 ay, float rin, float rout, float spin, out float alpha) {
    alpha = 0.0;
    vec2 q = vec2(dot(x, ax), dot(x, ay));
    float r = length(q);
    if (r < rin * 0.85 || r > rout * 1.25) return vec3(0.0);

    float phi = atan(q.y, q.x);
    float tex = diskTexture(r, phi, spin);

    float inner = smoothstep(rin * 0.85, rin * 1.18, r);
    float outer = 1.0 - smoothstep(rout * 0.50, rout * 1.22, r + (tex - 0.8) * 0.35);

    // Relativistic Doppler beaming (one side brighter/hotter as plasma orbits toward camera)
    float v = sqrt(0.45 / max(r - 0.6, 0.5)) * 0.36;
    vec3 vdir = normalize(cross(hn, x));
    float g = sqrt(1.0 - v * v) / max(1.0 - v * dot(vdir, -dir), 0.35);
    float beam = g * g * g;

    float temp = pow(rin / max(r, rin), 0.75) * 1.45;
    float tObs = temp * g * 0.9 + 0.12 * tex;
    vec3 col = diskColour(tObs);

    float intensity = pow(temp, 2.2) * beam * (0.45 + tex * 0.95) * inner * outer;
    alpha = saturate((0.35 + tex * 0.75) * inner * outer);
    return col * intensity * 2.4;
}

vec3 holePull(vec3 p, float pull) {
    float d = dot(p, p);
    return p * (pull / (d * d * sqrt(max(d, 1e-4))));
}

void main() {
    vec3 baseScene = texture(DiffuseSampler, texCoord).rgb;
    float fade = saturate(HoleNormal.w);
    if (fade <= 0.005 || HolePos.w <= 0.001) {
        fragColor = vec4(baseScene, 1.0);
        return;
    }

    float depth = texture(DepthSampler, texCoord).r;
    vec3 rd = viewDir(texCoord);
    vec3 ro = unproject(texCoord, 0.0);
    float sceneT = (depth >= 0.99999) ? 1e6 : length(unproject(texCoord, depth) - ro);

    float Rs = max(HolePos.w, 0.05);
    vec3 C = HolePos.xyz / Rs; // Camera-relative center in Rs units (camera at origin)
    float sceneRs = sceneT / Rs;

    float tc = dot(C, rd);
    vec3 toward = C - rd * tc;
    float b = length(toward);

    // ─── SUPERNOVA EXPLOSION MODE (same geodesic/screen-space tech) ───
    if (Supernova > 0.001) {
        if (tc < 0.0) {
            fragColor = vec4(baseScene, 1.0);
            return;
        }
        float p = saturate(Supernova);
        float env = (1.0 - p) * (1.0 - p);
        float shockR = 1.2 + p * 16.0;

        // Inverse gravitational / shockwave screen distortion along the expanding shell
        float shockDist = abs(b - shockR);
        float shockWave = exp(-shockDist * shockDist * 2.8) * env;
        vec2 warpedUv = texCoord;
        if (b > 0.01) {
            vec3 awayDir = normalize(rd + normalize(-toward) * shockWave * 0.14);
            vec4 clip = ViewProj * vec4(ro + awayDir * min(sceneT, 150.0), 1.0);
            if (clip.w > 0.001) {
                warpedUv = clamp(clip.xy / clip.w * 0.5 + 0.5, vec2(0.001), vec2(0.999));
            }
        }
        vec3 sceneCol = texture(DiffuseSampler, warpedUv).rgb;

        // Blinding white-gold-orange supernova core + expanding shock shell
        float coreFlash = exp(-b * b * mix(0.9, 0.04, p)) * (1.6 - p * 1.2);
        float innerShell = exp(-abs(b - shockR * 0.65) * 2.2) * env;
        float noiseDetail = vnoise3(toward * 1.2 + vec3(0.0, p * 8.0, p * 4.0));

        vec3 coreNovaCol = (DoomMode > 0.5) ? InnerColor : vec3(1.0, 0.96, 0.85);
        vec3 waveNovaCol = (DoomMode > 0.5) ? OuterColor : vec3(1.0, 0.55, 0.12);
        vec3 glowNovaCol = (DoomMode > 0.5) ? vec3(0.478, 0.102, 0.227) : vec3(0.95, 0.22, 0.05);

        vec3 novaCol = coreNovaCol * coreFlash * 2.2 * max(0.5, GlowIntensity)
                     + waveNovaCol * (shockWave * (1.8 + noiseDetail) + innerShell * 1.4) * max(0.5, GlowIntensity)
                     + glowNovaCol * exp(-b * 0.32) * env * 0.95;

        // Depth occlusion if solid terrain is closer than the explosion center
        float depthFade = smoothstep(tc - 2.0, tc + 1.0, sceneRs);
        vec3 finalRgb = sceneCol + novaCol * (0.35 + 0.65 * depthFade) * fade;
        fragColor = vec4(finalRgb, 1.0);
        return;
    }

    float rin = 1.65;
    float rout = 5.4;
    float reach = rout * 1.35;

    // Early out if ray is outside the gravitational sphere of influence or behind scene geometry
    if (tc + reach < 0.0 || b >= reach) {
        fragColor = vec4(baseScene, 1.0);
        return;
    }

    float s0 = max(tc - sqrt(max(reach * reach - b * b, 0.0)), 0.0);
    if (s0 > sceneRs) {
        fragColor = vec4(baseScene, 1.0);
        return;
    }

    vec3 hn = normalize(HoleNormal.xyz);
    vec3 ax, ay;
    buildBasis(hn, ax, ay);

    vec3 pos = rd * s0 - C;
    vec3 vel = rd;
    vec3 hv = cross(pos, vel);
    float h2 = dot(hv, hv);
    float pull = -1.5 * h2;
    float travelled = s0;
    bool fell = false;

    vec3 diskLight = vec3(0.0);
    float diskAlpha = 0.0;
    float spin = GameTime * 35.0;

    // Geodesic raytracing around the Schwarzschild black hole (RimuLib method)
    int maxStepCount = int(clamp(MaxSteps, 24.0, 88.0));
    for (int i = 0; i < 88; i++) {
        if (i >= maxStepCount) break;
        float r = length(pos);
        if (r < 1.0) {
            fell = true;
            break;
        }
        if (r > reach * 1.02 && dot(pos, vel) > 0.0) break;
        if (travelled > sceneRs) break;

        float ds = clamp((r - 1.0) * mix(0.18, 0.34, smoothstep(2.0, 5.5, r)), 0.04, 1.6);
        float dt = ds / length(vel);
        vec3 prev = pos;
        vec3 k1 = holePull(pos, pull);
        vec3 pMid = pos + vel * (0.5 * dt);
        vec3 vMid = vel + k1 * (0.5 * dt);
        vec3 k2 = holePull(pMid, pull);
        pos += vMid * dt;
        vel += k2 * dt;
        travelled += ds;

        // Check intersection with inclined accretion disk plane
        float y0 = dot(prev, hn);
        float y1 = dot(pos, hn);
        if (y0 * y1 < 0.0 && diskAlpha < 0.98) {
            float f = y0 / (y0 - y1);
            vec3 hitPos = mix(prev, pos, f);
            hitPos -= hn * dot(hitPos, hn);
            vec3 d = normalize(vel);
            float a;
            vec3 e = diskEmit(hitPos, d, hn, ax, ay, rin, rout, spin, a);
            diskLight += e * (1.0 - diskAlpha);
            diskAlpha += a * (1.0 - diskAlpha);
        }
    }

    vec3 bentDir = normalize(vel);

    // Sample background scene with gravitational lensing distortion
    vec3 bgCol = baseScene;
    if (!fell) {
        // Project bent ray onto screen UV to warp Minecraft's actual sky/terrain!
        vec3 worldTarget = ro + bentDir * min(sceneT, 200.0);
        vec4 clip = ViewProj * vec4(worldTarget, 1.0);
        if (clip.w > 0.001) {
            vec2 warpedUv = clip.xy / clip.w * 0.5 + 0.5;
            if (warpedUv.x > 0.002 && warpedUv.x < 0.998 && warpedUv.y > 0.002 && warpedUv.y < 0.998) {
                float bendMask = smoothstep(reach, rout * 0.65, b) * smoothstep(tc - reach, tc + reach, sceneRs);
                vec2 finalUv = mix(texCoord, warpedUv, bendMask * 0.72 * fade);
                bgCol = texture(DiffuseSampler, clamp(finalUv, vec2(0.001), vec2(0.999))).rgb;
            }
        }
    }

    // Photon ring around the event horizon shadow
    float photonRing = exp(-max(sqrt(h2) - 2.598, 0.0) / 0.14);
    vec3 ringBase = (DoomMode > 0.5) ? mix(OuterColor, InnerColor, photonRing * 0.65) : vec3(1.0, 0.55, 0.18);
    vec3 ringCol = ringBase * photonRing * 1.45 * max(0.5, GlowIntensity) * (1.0 - diskAlpha);

    vec3 holeCol = fell ? (diskLight * max(0.5, GlowIntensity)) : (bgCol * (1.0 - diskAlpha) + diskLight * max(0.5, GlowIntensity) + ringCol);

    // Subtle dark purple-black gravitational vignette near core
    float coreDark = smoothstep(2.4, 1.15, b);
    if (!fell && diskAlpha < 0.5) {
        holeCol = mix(holeCol, holeCol * 0.65, coreDark * 0.45);
    }

    vec3 finalRgb = mix(baseScene, holeCol, fade);
    fragColor = vec4(finalRgb, 1.0);
}
