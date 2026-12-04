#version 330 core

layout (location = 0) in vec3 vertexPosition_modelspace;
layout (location = 1) in vec2 uTexture;
layout (location = 2) in vec3 normal;

uniform mat4 MVP;
uniform mat4 MODEL;

out vec2 UV;
out vec3 vNormal;

void main() {
    gl_Position = MVP * vec4(vertexPosition_modelspace, 1);
    UV = uTexture;
    vNormal = mat3(MODEL) * normal;   // 法线变换到世界空间
}