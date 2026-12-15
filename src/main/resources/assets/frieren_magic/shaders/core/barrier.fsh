#version 150
uniform vec4 ColorModulator;
in vec4 vertexColor;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    vec2 p = abs(2.0 * texCoord0 - 1.0) * vec2(1.18, 1.02191);
    float d = max(p.y, dot(p, vec2(.8660254, .5))) - .8660254;
    float aa = clamp(.55 * fwidth(d), .004, .08);
    float seam = 1.0 - smoothstep(.012, .027 + aa, abs(d));
    float glow = exp(-abs(d) * 20.0);
    float film = (1.0 - smoothstep(-aa, aa, d)) * (.075 + .065 * texCoord0.y);
    float impact = smoothstep(.60, .98, vertexColor.r);
    film *= 1.0 + 3.2 * impact;
    float alpha = min(1.0, film + .75 * seam + .25 * glow);
    vec3 rgb = mix(vec3(.12,.73,.85), vertexColor.rgb, .8 * seam + .2 * glow);
    if (vertexColor.g < .75) {
        vec2 q = texCoord0 - .5;
        float split = q.x - .32 * q.y + .14 * abs(q.y) + .043 * sin(q.y * 19.0);
        if (vertexColor.g < .5 && ((vertexColor.g < .25) != (split < 0.0))) discard;
        float branch = abs(q.y - .15 - .48 * q.x) + max(0.0, -q.x);
        float fissure = (1.0 - smoothstep(.003, .012 + aa * .3, min(abs(split), branch))) * step(d, 0.0);
        rgb = mix(vec3(rgb.r, .94, 1.0), vec3(.92,1.0,1.0), fissure);
        alpha = max(alpha, .94 * fissure);
    }
    fragColor = vec4(rgb, alpha * vertexColor.a) * ColorModulator;
}
