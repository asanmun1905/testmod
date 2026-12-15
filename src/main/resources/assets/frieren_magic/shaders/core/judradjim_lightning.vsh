#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 ShieldPlane;

out vec4 vertexColor;
out vec2 texCoord0;

void main() {
    float behind = min(dot(ShieldPlane, vec4(Position,1.)),0.);
    gl_Position = ProjMat * ModelViewMat * vec4(Position-behind*ShieldPlane.xyz,1.);
    vertexColor = Color;
    texCoord0 = UV0;
}
