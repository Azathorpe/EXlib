#version 330 core

in vec2 UV;
out vec4 color;

uniform bool useTexture;
uniform vec3 baseColor;
uniform sampler2D uTexture;
uniform float opacity;

void main() {
    vec4 tex = useTexture ? texture(uTexture, UV) : vec4(baseColor, 1.0);
    color = vec4(tex.rgb, tex.a * opacity);
}
