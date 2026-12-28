#version 330 core

in vec2 UV;
in vec3 vBaseColor;
out vec3 color;

uniform bool useTexture;
uniform sampler2D uTexture;

void main() {
    color = useTexture ? texture(uTexture, UV).rgb : vBaseColor;
}
