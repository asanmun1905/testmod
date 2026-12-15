#version 150
uniform vec4 ColorModulator;
in vec4 vertexColor;
in vec2 texCoord0;
out vec4 fragColor;

// R carries the impact pulse. B is a stable per-cell seed. G encodes
// progressive wear (128..255) or one of four disjoint pieces (0..127).
// Piecewise linear faults keep the silhouette angular, even at close range.
float fault(float t, float seed) {
    float i = floor(t);
    vec2 h = fract(sin(vec2(i,i+1.)*47.13 + seed*15.61) * 723.91);
    return mix(h.x,h.y,fract(t))-.5;
}
void main() {
    vec2 q = (2.0 * texCoord0 - 1.0) * vec2(1.18, 1.02191);
    vec2 p = abs(q);
    float d = max(p.y, dot(p, vec2(.8660254, .5))) - .8660254;
    float aa = clamp(.55 * fwidth(d), .004, .08);
    float seam = 1.0 - smoothstep(.012, .027 + aa, abs(d));
    float glow = exp(-abs(d) * 20.0);
    float film = (1.0 - smoothstep(-aa, aa, d)) * (.075 + .065 * texCoord0.y);
    float impact = smoothstep(.60, .98, vertexColor.r);
    film *= 1.0 + 2.4 * impact;
    float alpha = min(1.0, film + .75 * seam + .25 * glow);
    vec3 rgb = mix(vec3(.12,.73,.85), vec3(vertexColor.r,.99,1), .8 * seam + .2 * glow);
    float code = floor(vertexColor.g * 255.0 + .5);
    bool loose = code < 128.0;
    float wear = min(1.0,(255.0-code)/127.0);
    if (wear > 0.0) {
        float a = vertexColor.b * 6.2831853;
        float c = cos(a), s = sin(a);
        vec2 v = mat2(c,-s,s,c)*q;
        v -= .16*vec2(sin(a*7.),cos(a*3.));
        // Two irregular fractures meet off centre. Each branch has an
        // independent kink, but intact and detached pixels share the same cut.
        float x = v.x + .26*abs(v.y) + .118*fault(v.y*6.,a) - .08;
        float y = v.y + (x < 0. ? -.37 : .19)*v.x + .103*fault(v.x*8.,a+1.);
        float part = step(0.,x) + 2.*step(0.,y);
        if (loose && floor(code/32.) != part) discard;
        float fork = abs(y + .64*(abs(x)-.27) + .056*fault(x*13.,a+2.)) + max(0.,.27-abs(x));
        float furrow = min(abs(x),abs(y));
        float reach = 1. - smoothstep(1.47*wear-.13,1.47*wear+.04,length(v));
        float primary = 1.-smoothstep(.007,.019+aa,furrow);
        float secondary = (1.-smoothstep(.002,.009+.6*aa,fork))*smoothstep(.38,.95,wear);
        float crack = max(primary,secondary)*reach*step(d,0.);
        float frost = exp(-furrow*13.)*reach*step(d,0.);
        rgb = mix(rgb, vec3(.90,1.,1.), crack);
        alpha = min(1.,alpha + .16*frost + .86*crack);
        if (loose) alpha = max(alpha, .31*step(d,0.));
    }
    fragColor = vec4(rgb,alpha*vertexColor.a)*ColorModulator;
}
