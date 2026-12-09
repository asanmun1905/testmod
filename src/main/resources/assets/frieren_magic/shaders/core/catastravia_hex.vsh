#version 150

in vec3 Position;
in vec4 Color;
in vec2 UV0;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 vertexColor;
out vec2 texCoord0;
out vec3 viewPos;
out vec3 viewNormal;

void main() {
    vec3 worldNormal = normalize(Color.rgb * 2.0 - 1.0);
    vec4 mvPos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * mvPos;
    viewPos = mvPos.xyz;
    viewNormal = normalize(mat3(ModelViewMat) * worldNormal);
    vertexColor = Color;
    texCoord0 = UV0;
}
