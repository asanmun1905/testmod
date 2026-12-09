#version 150

uniform vec4 ColorModulator;
uniform float DebugMode;
uniform float TimeSec;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    if (DebugMode > 0.5) {
        float bx = min(texCoord0.x, 1.0 - texCoord0.x);
        float by = min(texCoord0.y, 1.0 - texCoord0.y);
        float border = step(min(bx, by), 0.035);
        vec3 dbgCol = mix(vec3(1.0, 0.04, 0.12) * 0.35, vec3(1.0, 0.95, 0.84), border);
        float dbgAlpha = mix(0.30, 0.95, border);
        fragColor = vec4(dbgCol * dbgAlpha, dbgAlpha) * ColorModulator;
        return;
    }

    vec2 p = (texCoord0 - 0.5) * 2.0;
    float r = length(p);
    float edgeMask = smoothstep(0.96, 0.48, r);
    if (edgeMask <= 0.001) discard;

    float ax = abs(p.x);
    float ay = abs(p.y);
    float spikeH = exp(-ay * (10.0 + ax * 18.0)) * smoothstep(0.95, 0.05, ax);
    float spikeV = exp(-ax * (10.0 + ay * 18.0)) * smoothstep(0.95, 0.05, ay);

    // Arcos cortos oscilando en las puntas de la estrella
    float tipArcH = exp(-abs(r - 0.72) * 26.0) * smoothstep(0.28, 0.02, ay) * (0.55 + 0.45 * sin(TimeSec * 22.0 + p.x * 12.0));
    float tipArcV = exp(-abs(r - 0.72) * 26.0) * smoothstep(0.28, 0.02, ax) * (0.55 + 0.45 * cos(TimeSec * 22.0 + p.y * 12.0));

    float core = exp(-r * r * 16.0);
    float halo = exp(-r * 4.2) * 0.38 * edgeMask;
    float shape = clamp((spikeH + spikeV) * 0.95 + (tipArcH + tipArcV) * 0.65 + core * 1.2 + halo, 0.0, 1.0) * edgeMask;

    float alpha = shape * vertexColor.a;
    if (alpha < 0.01) discard;

    // Paleta Doom: rojo #ff0a1e exterior + núcleo crema #fff3d6
    vec3 red = vec3(1.0, 0.039, 0.118);
    vec3 cream = vec3(1.0, 0.953, 0.839);
    vec3 col = mix(red, cream, smoothstep(0.50, 0.96, core));
    vec3 outRgb = clamp(col * alpha * 1.85, vec3(0.0), vec3(2.8));

    fragColor = vec4(outRgb, alpha) * ColorModulator;
}
