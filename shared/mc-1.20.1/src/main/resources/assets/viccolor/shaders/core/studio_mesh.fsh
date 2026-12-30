#version 150
// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
uniform sampler2D Atlas;
in vec2 texCoord;
in vec4 tint;
out vec4 fragColor;
void main() {
    vec4 c = texture(Atlas, texCoord) * tint;
    if (c.a < 0.001) discard;
    fragColor = c;
}
