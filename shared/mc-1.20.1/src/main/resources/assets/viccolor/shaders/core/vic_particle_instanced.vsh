#version 150
// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt

in vec3 Position;
in vec2 UV0;

in vec3 InstanceCenter;
in float InstanceScale;
in vec4 InstanceColor;
in ivec2 InstanceUV2;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 BillboardMat;
uniform int FogShape;
uniform int IrisMode;
uniform int ViewSpaceBillboard;

out float vertexDistance;
out vec2 texCoord0;
out vec4 vertexColor;

float fog_distance(mat4 modelViewMat, vec3 pos, int shape) {
    if (shape == 0) {
        return length((modelViewMat * vec4(pos, 1.0)).xyz);
    } else {
        float distXZ = length((modelViewMat * vec4(pos.x, 0.0, pos.z, 1.0)).xyz);
        float distY = length((modelViewMat * vec4(0.0, pos.y, 0.0, 1.0)).xyz);
        return max(distXZ, distY);
    }
}

void main() {
    vec3 local = Position * InstanceScale;
    vec3 pos;
    if (ViewSpaceBillboard != 0) {
        vec3 right = vec3(ModelViewMat[0][0], ModelViewMat[1][0], ModelViewMat[2][0]);
        vec3 up = vec3(ModelViewMat[0][1], ModelViewMat[1][1], ModelViewMat[2][1]);
        pos = InstanceCenter + right * local.x + up * local.y;
    } else {
        pos = InstanceCenter + BillboardMat * local;
    }

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(ModelViewMat, pos, FogShape);
    texCoord0 = UV0;
    vertexColor = InstanceColor * texelFetch(Sampler2, InstanceUV2 / 16, 0);
}
