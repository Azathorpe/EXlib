#version 330 core

layout (location = 0) in vec3 vertexPosition_modelspace;
layout (location = 1) in vec2 uTexture;
// 每实例模型矩阵（列向量）与颜色
layout (location = 2) in vec4 instanceModel0;
layout (location = 3) in vec4 instanceModel1;
layout (location = 4) in vec4 instanceModel2;
layout (location = 5) in vec4 instanceModel3;
layout (location = 6) in vec3 instanceColor;

uniform mat4 MVP;   // view-projection 矩阵，不包含模型矩阵

out vec2 UV;
out vec3 vBaseColor;

void main() {
    mat4 model = mat4(instanceModel0, instanceModel1, instanceModel2, instanceModel3);
    gl_Position = MVP * model * vec4(vertexPosition_modelspace, 1.0);
    UV = uTexture;
    vBaseColor = instanceColor;
}
