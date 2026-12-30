#version 150
// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
uniform mat4 Projection;
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 texCoord;
out vec4 tint;
void main() {
    gl_Position = Projection * vec4(Position, 1.0);
    texCoord = UV0;
    tint = Color;
}
