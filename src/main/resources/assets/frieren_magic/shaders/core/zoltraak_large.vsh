#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;
uniform float ExpandProgress;

out vec4 vertexColor;
out vec2 texCoord0;
out vec3 viewPos;
uniform vec3 BeamAxis;
uniform vec4 ShieldPlane;
flat out vec3 viewAxis;
out vec3 viewNormal;

void main() {
    vec3 worldNormal = normalize(Color.rgb * 2.0 - 1.0);

    // Desplazamiento sutil e irregular de vértices con ruido animado para que el contorno respire (~3 Hz)
    float t = GameTime * 1200.0;
    float ang = UV0.y * 6.2831853;
    float n = sin(UV0.x * 28.0 - t * 6.5 + sin(ang * 3.0)) * 0.55
            + cos(UV0.x * 13.0 + t * 3.8 - cos(ang * 5.0)) * 0.45;
    float breath = 1.0 + 0.25 * sin(t * 18.85);
    float amp = 0.085 * breath * smoothstep(0.0, 0.08, UV0.x) * (1.0 - smoothstep(0.95, 1.0, UV0.x));
    vec3 displacedPos = Position + worldNormal * (n * amp);

    // Stop the near side of an oblique cross-section on the shield, including displacement.
    float behind = UV0.x > 9.0 ? 0.0 : min(dot(ShieldPlane, vec4(displacedPos, 1.0)), 0.0);
    float incidence = dot(ShieldPlane.xyz, BeamAxis);
    if (UV0.x <= 9. && incidence < -.15) {
        // Extend the far half of the cap too. Project along the incident ray
        // so an angled cut retains the beam footprint used by BarrierPlane.
        float distance = dot(ShieldPlane, vec4(displacedPos, 1.));
        bool endFace = UV0.x > 4.5;
        bool lastRing = UV0.x == 1. && ExpandProgress >= .999;
        displacedPos -= ((endFace || lastRing) ? distance : behind) * BeamAxis / incidence;
    } else {
        displacedPos -= behind * ShieldPlane.xyz;
    }
    vec4 mvPos = ModelViewMat * vec4(displacedPos, 1.0);
    gl_Position = ProjMat * mvPos;
    viewPos = mvPos.xyz;
    viewAxis = normalize(mat3(ModelViewMat) * BeamAxis);
    viewNormal = normalize(mat3(ModelViewMat) * worldNormal);
    vertexColor = Color;
    texCoord0 = UV0;
}
