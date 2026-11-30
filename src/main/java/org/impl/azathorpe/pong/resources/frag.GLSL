#version 330 core

in vec2 UV;
out vec3 color;

// Values that stay constant for the whole mesh.
uniform sampler2D uTexture;

void main() {
    color = texture(uTexture, UV).rgb;
    //    color = fragmentColor;
}