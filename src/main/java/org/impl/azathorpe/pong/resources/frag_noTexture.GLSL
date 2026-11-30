#version 330 core

in vec3 fragmentColor;
out vec3 color;

// Values that stay constant for the whole mesh.
uniform sampler2D myTextureSampler;

void main() {
//    color = texture( myTextureSampler, UV ).rgb;
    color = fragmentColor;
}