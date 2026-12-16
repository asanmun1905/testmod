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
    // 10 seal lip, 12 impact fan, 14 transmitted ink, 16 flame, 18 peripheral ink, 20 seal lip.
    if (texCoord0.x > 9.) {
        float kind = 2.*floor(texCoord0.x*.5);
        float u = texCoord0.x-kind;
        float y = abs(2.*texCoord0.y-1.);
        if (kind == 20.) {
            float arc = fract(u + vertexColor.r);
            float ticks = abs(fract(arc*48.)-.5);
            float rune = 1.-smoothstep(.15,.26,ticks*2.7 + abs(texCoord0.y-.72));
            float ring = 1.-smoothstep(.028,.12,abs(texCoord0.y-.36));
            float shine = pow(.5+.5*cos(arc*18.84956),4.);
            float pearl = max(ring, rune)*(.72+.28*shine);
            float halo = .22*exp(-5.*y*y);
            if (pearl + halo < .035) discard;
            fragColor = vec4(mix(vec3(.33,.21,.6),vec3(1.,.96,1.),pearl),
                             min(1.,pearl + halo)*fade)*ColorModulator;
            return;
        }
        float t = GameTime*1200.;
        float seed = 49.*vertexColor.r;
        // Draw ink back into the seal and away from the contact.
        float v = u*7. + (kind == 10. ? 4. : -5.)*t + seed;
        float smoke = vnoise(vec2(v,texCoord0.y*3.+seed));
        float dust = hash21(floor(gl_FragCoord.xy)+mod(floor(t*23.),211.));
        float edge = y + .24*(smoke-.5)+.19*(dust-.5);
        float opacity = (1.-smoothstep(.87,1.04,edge))*(1.-smoothstep(.69,1.,u));
        vec3 col;
        if (kind == 18.) {
            // Adjacent strips share one dark body. Limit the highlights to
            // broken, travelling crests instead of outlining every strip.
            float crest = smoothstep(.47,.86,smoke+.27*(dust-.5));
            col = mix(vec3(.006,.003,.022),vec3(.095,.06,.18),crest*edge);
            col += vec3(.97,.91,1.)*smoothstep(.76,.97,edge)*crest*crest;
        } else if (kind == 16.) {
            opacity *= (1.-smoothstep(.44,.99,y))*(.64+.36*smoke);
            float flame = smoothstep(.29,.64,smoke+.25*y);
            col = mix(vec3(.09,.005,.14),vec3(1.,.04,.012),flame);
            col += vec3(.6,.47,.12)*smoothstep(.68,.92,edge);
        } else {
            bool shock = kind > 11. && kind < 13.;
            vec3 tint = shock ? vec3(.21,.125,.33) : vec3(.17,.105,.48);
            float streak = clamp(edge + .24*(smoke-.5),0.,1.);
            col = mix(vec3(.004,.002,.013),tint,smoothstep(.31,.67,streak));
            col = mix(col,vec3(.99,.94,1.),smoothstep(.63,.82,streak));
            if (shock || kind == 10.) {
                float curl = vnoise(vec2(v*1.6, y*4.+smoke*3.));
                float lace = smoothstep(.44,.8,curl+.28*(dust-.5));
                col *= .37+.63*lace;
                col += vec3(.95,.89,1.)*lace*smoothstep(.57,.84,edge);
                opacity *= 1.-smoothstep(.52,.95,u)*smoothstep(.38,.72,curl);
            }
            if (kind == 14.) {
                // Leave gaps between glints when multiple cells give way.
                float glint = smoothstep(.44,.84,smoke + .32*(dust-.5));
                col *= vec3(.18,.12,.38) + vec3(.82,.88,.62)*glint;
            }
        }
        if (opacity*fade < .035) discard;
        fragColor = vec4(col,opacity*fade)*ColorModulator;
        return;
    }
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
        vec3 col = mix(ink,vec3(.19,.115,.38),smoothstep(.76,.932,edge));
        col = mix(col,vec3(.98,.95,1.),smoothstep(.907,.981,edge));
        if (contact) {
            float a = atan(p.y,p.x+.00001);
            vec2 dir = p/max(.001,radius);
            float ray = vnoise(dir*5.7 + .016*clock);
            float filament = pow(abs(cos(7.*a+1.12*sin(5.*a+radius*4.)+.61*cloud)),18.);
            filament *= smoothstep(.18,.75,ray)*smoothstep(.06,.21,radius);
            float strands = filament * (1.-smoothstep(.24,.83+.14*grain,radius));
            float flash = (1.-smoothstep(.04,.44, radius))*(.86+.38*cloud);
            col += vec3(.94,.88,1.)*(flash + .85*strands);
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
