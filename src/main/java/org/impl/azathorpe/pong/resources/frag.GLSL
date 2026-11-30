#version 330 core

in vec2 UV;
out vec3 color;

uniform bool useTexture;
uniform vec3 baseColor;
uniform sampler2D uTexture;

void main() {
    color = useTexture ? texture(uTexture, UV).rgb : baseColor;
}
