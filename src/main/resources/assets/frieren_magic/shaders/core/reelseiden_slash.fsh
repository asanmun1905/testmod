#version 150

uniform vec4 ColorModulator;
uniform float GameTime;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // Taper crescent smoothly to needle-sharp tips at both ends
    float arcProfile = sin(clamp(texCoord0.x, 0.0, 1.0) * 3.14159265);
    float r = abs(texCoord0.y - 0.5) * 2.0;

    // Razor-thin blinding spatial cut + subtle air-refraction shimmer
    float blade = exp(-r * 10.5) * arcProfile;
    float shimmer = 0.85 + 0.15 * sin(texCoord0.x * 45.0 - GameTime * 600.0);
    float aura = exp(-r * 3.2) * 0.35 * arcProfile * shimmer;

    float alpha = clamp(blade + aura, 0.0, 1.0) * vertexColor.a;
    if (alpha < 0.01) {
        discard;
    }

    vec3 col = mix(vertexColor.rgb, vec3(1.0, 1.0, 1.0), clamp(blade * 1.4, 0.0, 1.0));
    fragColor = vec4(col, alpha) * ColorModulator;
}
