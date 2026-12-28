#version 330 core

in vec2 UV;
in vec3 vNormal;
out vec3 color;

uniform bool useTexture;
uniform vec3 baseColor;
uniform sampler2D uTexture;

uniform vec3 uLightDir;   // 光线传播方向（世界空间）
uniform float uAmbient;   // 环境光强度

void main() {
    vec3 base = useTexture ? texture(uTexture, UV).rgb : baseColor;

    // 漫反射
    vec3 N = normalize(vNormal);
    vec3 L = normalize(-uLightDir);           // 指向光源
    float diff = max(dot(N, L), 0.0);

    // 环境光 + 漫反射
    float light = uAmbient + (1.0 - uAmbient) * diff;
    color = base * light;
}