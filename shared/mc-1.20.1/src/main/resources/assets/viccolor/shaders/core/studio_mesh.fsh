#version 150
uniform sampler2D Atlas;
in vec2 texCoord;
in vec4 tint;
out vec4 fragColor;
void main() {
    vec4 c = texture(Atlas, texCoord) * tint;
    if (c.a < 0.001) discard;
    fragColor = c;
}
