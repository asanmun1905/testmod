#version 150

uniform vec4 ColorModulator;
uniform float DebugMode;
uniform float MaxIntensity;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // Modo depuración (ii): dibuja el quad plano con contorno para inspeccionar geometría
    if (DebugMode > 0.5) {
        float bx = min(texCoord0.x, 1.0 - texCoord0.x);
        float by = min(texCoord0.y, 1.0 - texCoord0.y);
        float border = step(min(bx, by), 0.035);
        vec3 dbgCol = mix(vertexColor.rgb * 0.25, vec3(0.0, 1.0, 1.0), border);
        float dbgAlpha = mix(0.28, 0.95, border);
        fragColor = vec4(dbgCol * dbgAlpha, dbgAlpha) * ColorModulator;
        return;
    }

    vec2 p = (texCoord0 - 0.5) * 2.0;
    float r = length(p);

    // Caída radial estricta a 0 antes del borde del quad (nunca se ven bordes cuadrados)
    float edgeMask = smoothstep(0.96, 0.50, r);
    if (edgeMask <= 0.001) discard;

    // Estrella procedural de 4 puntas por SDF + caída radial suave
    float ax = abs(p.x);
    float ay = abs(p.y);
    float spikeH = exp(-ay * (9.0 + ax * 16.0)) * smoothstep(0.95, 0.04, ax);
    float spikeV = exp(-ax * (9.0 + ay * 16.0)) * smoothstep(0.95, 0.04, ay);
    float core = exp(-r * r * 18.0);
    float halo = exp(-r * 5.2) * 0.24 * edgeMask;

    float shape = clamp((spikeH + spikeV) * 0.85 + core * 1.10 + halo, 0.0, 1.0) * edgeMask;
    float alpha = shape * vertexColor.a;
    if (alpha < 0.01) discard;

    // Núcleo blanco pequeño con degradado a dorado (#ffe566) y tope estricto de saturación (sin negro)
    vec3 gold = max(vertexColor.rgb, vec3(0.0));
    vec3 col = mix(gold, vec3(1.0), smoothstep(0.55, 0.96, core));
    vec3 outRgb = clamp(col * alpha, vec3(0.0), vec3(max(0.5, MaxIntensity)));

    fragColor = vec4(outRgb, alpha) * ColorModulator;
}
