#version 150
uniform vec4 ColorModulator;
in vec4 vertexColor;
in vec2 texCoord0;
out vec4 fragColor;

// Separate UV intervals select analytic shapes without rebinding a texture per particle.
void main() {
    float kind = floor(texCoord0.x * 0.5);
    vec2 p = vec2(texCoord0.x - kind * 2.0, texCoord0.y) * 2.0 - 1.0;
    vec2 a = abs(p);
    float aa = clamp(max(fwidth(p.x), fwidth(p.y)), 0.008, 0.18);
    float light;
    float white;
    if (kind < 0.5) { // Tapered travelling filament
        float span = max(0.0, 1.0 - p.x*p.x);
        float d = a.y / max(0.04, span);
        white = 1.0 - smoothstep(0.0, 0.13 + aa, d);
        light = (white + 0.46 * exp(-4.2*d)) * span;
    } else if (kind < 1.5) { // Folded petal with a cleft at its outer tip
        float x = p.x + 0.14 * p.y*p.y;
        float d = length(vec2(x * (1.45 - 0.50*p.y), p.y)) + 0.22 * exp(-45.0*x*x)*max(p.y,0.0);
        white = 0.36 * (1.0 - smoothstep(0.0, 0.06 + aa, abs(x))) + 0.27 * max(p.y,0.0);
        light = (1.0 - smoothstep(0.82-aa, 0.86+aa, d)) * (0.76 + 0.24*p.x);
    } else if (kind < 2.5) { // Four-ray diffraction
        float d = a.x + a.y + 6.0*a.x*a.y;
        white = 1.0 - smoothstep(0.08, 0.38, d);
        light = 1.0 - smoothstep(0.0, 0.90, d) + 0.26 * exp(-5.0*length(p));
    } else if (kind < 3.5) { // Bevelled ice
        float d = a.y + 1.35*a.x;
        white = (p.x > 0.0 ? 0.12 : 0.55) + 0.4 * smoothstep(0.6,0.93,d);
        light = (1.0 - smoothstep(0.9-aa,0.95+aa,d)) * (0.65+0.3*p.y);
    } else if (kind < 4.5) { // Shaft of light
        float d = a.x / (0.74 + 0.22*p.y);
        white = 0.6 * exp(-10.0*d);
        light = exp(-3.8*d) * (1.0-smoothstep(0.45,1.0,a.y)) * (1.0-smoothstep(0.75,1.0,a.x));
    } else if (kind < 5.5) { // Flat-topped hexagon
        float d = max(a.y, a.x + 0.5*a.y);
        float edge = abs(d - 0.86);
        white = 1.0 - smoothstep(0.0, 0.023 + aa, edge);
        light = (0.75*white + 0.35*exp(-19.0*edge)) * (1.0-smoothstep(0.94,1.0,d));
    } else if (kind < 6.5) { // Narrow scanning arc
        float d = abs(length(p)-0.76);
        white = 1.0-smoothstep(0.0,0.018+aa,d);
        light = (white+0.38*exp(-22.0*d)) * (0.58+0.42*p.x);
    } else if (kind < 7.5) { // Five rounded lobes and a bright pollen centre
        float r = length(p);
        float angle = atan(p.y, abs(p.x) + 0.0001);
        float edge = 0.62 + 0.18 * sin(5.0 * angle);
        float centre = 1.0 - smoothstep(0.10, 0.20 + aa, r);
        white = 0.80 * centre + 0.15 * smoothstep(0.40, 0.80, r);
        light = (0.70 + 0.25 * centre) * (1.0 - smoothstep(edge-aa, edge+aa, r));
    } else { // Chipped earth fragment with two planar faces
        float edge = max(max(a.y - 0.68, a.x - 0.74), abs(p.x + 0.55 * p.y) - 0.78);
        float facet = smoothstep(-aa, aa, p.x + 0.42 * p.y - 0.04);
        white = 0.13 * facet;
        light = (0.43 + 0.40 * facet) * (1.0 - smoothstep(-aa, aa, edge));
    }
    float opacity = clamp(light * vertexColor.a, 0.0, 1.0);
    if (opacity < 0.004) discard;
    vec3 tint = mix(vertexColor.rgb, vec3(1.0), clamp(white,0.0,1.0));
    fragColor = vec4(tint * opacity, opacity) * ColorModulator;
}
