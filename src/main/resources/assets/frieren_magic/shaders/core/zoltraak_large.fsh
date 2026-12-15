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
    // Projected radius gives the same ink-to-rim ratio at oblique angles.
    float r = sqrt(max(0.0, 1.0 - ndotv * ndotv));
    vec3 ink = mix(vec3(.006,.004,.014), vec3(.038,.023,.122), smoothstep(.64,.93,r));
    // Planar coordinates avoid a triangular seam around the arriving front.
    if (cap && texCoord0.x > 1.5) {
        bool contact = texCoord0.x > 4.5;
        vec2 p = texCoord0 - vec2(contact ? 6. : 3., 0.);
        float radius = length(p);
        float clock = floor(GameTime * 21600.);
        float grain = hash21(floor(gl_FragCoord.xy) + mod(clock,251.));
        float cloud = vnoise(p*15. + .19*clock);
        float edge = radius + .075*(grain-.5) + .088*(cloud-.5);
        vec3 col = mix(ink,vec3(.17,.14,.59),smoothstep(.76,.932,edge));
        col = mix(col,vec3(.89,.97,1.),smoothstep(.907,.981,edge));
        if (contact) {
            float a = atan(p.y,p.x+.00001);
            vec2 dir = p/max(.001,radius);
            float ray = vnoise(dir*5.7 + .016*clock);
            float filament = pow(abs(cos(7.*a+1.12*sin(5.*a+radius*4.)+.61*cloud)),18.);
            filament *= smoothstep(.18,.75,ray)*smoothstep(.06,.21,radius);
            float strands = filament * (1.-smoothstep(.24,.83+.14*grain,radius));
            float flash = (1.-smoothstep(.04,.44, radius))*(.86+.38*cloud);
            col += vec3(.34,.81,1.)*(flash + .85*strands);
        }
        fragColor = vec4(col,fade)*ColorModulator;
        return;
    }
    if (cap || r < .70) {
        fragColor = vec4(ink, fade) * ColorModulator;
        return;
    }
    float t = floor(GameTime * 1200.0 * 18.0);
    vec2 uv = vec2(texCoord0.x * 64.0 - t * .38, texCoord0.y * 45.0);
    float dust = hash21(floor(gl_FragCoord.xy) + mod(t, 251.0));
    float roll = vnoise(uv * vec2(.37,.52)) - .5;
    float clump = vnoise(uv + vec2(roll * 3.2, roll * 1.4)) - .5;
    float stipple = (dust - .5) * .115 + clump * .089 + roll * .094;
    float edge = r + stipple * (1.0 - smoothstep(.96,.998,r));
    float fringe = smoothstep(.738, .875, edge);
    float chalk = smoothstep(.907,.958,edge);
    float crest = (1.0 - ExpandProgress) * smoothstep(.82,1.0,texCoord0.x);
    vec3 light = mix(vec3(.84,.97,1.0), RimColor,.45) * clamp(GlowIntensity, .65, 1.4);
    vec3 indigo = vec3(.155,.135,.58) * (.7 + dust * .65);
    vec3 col = mix(ink, mix(indigo, light, chalk + crest * .05), fringe);
    col += vec3(.14,.16,.28) * smoothstep(.79,.99,r);
    fragColor = vec4(col, fade) * ColorModulator;
}
