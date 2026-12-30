#version 430
// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt

in vec3 Position;
in vec2 UV0;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 BillboardMat;
uniform int FogShape;
uniform int IrisMode;

uniform vec3 CameraPos;
uniform float PartialTick;

struct ParticleRecord {
    vec3 origin;
    float speedScale;
    vec3 localOffset;
    float particleType;
    vec3 orbitPivot;
    float _p1;
    vec3 orbitRotSpeed;
    float _p2;
    vec3 wholeVel;
    float scaleConst;
    vec4 colorConst;
    float baseQuadSize;
    float maxAge;
    uint lifetime;
    uint flags;
    vec3 worldPos;
    float age;
    vec3 prevWorldPos;
    float quadSize;
    vec3 orbitRot;
    float _s0;
    vec3 wholeOffset;
    uint packedLight;
};

layout(std430, binding = 0) readonly buffer ParticleRecordBuffer {
    ParticleRecord records[];
};

layout(std430, binding = 1) readonly buffer DrawIndexBuffer {
    uint drawIndices[];
};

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
    uint slot = drawIndices[gl_InstanceID];
    ParticleRecord inst = records[slot];

    vec3 world = mix(inst.prevWorldPos, inst.worldPos, PartialTick);
    vec3 center = world - CameraPos;

    vec3 local = Position * inst.quadSize;
    vec3 pos = center + BillboardMat * local;

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(ModelViewMat, pos, FogShape);
    texCoord0 = UV0;

    ivec2 lightUv = ivec2(int(inst.packedLight & 0xFFFFu), int((inst.packedLight >> 16u) & 0xFFFFu));
    vertexColor = inst.colorConst * texelFetch(Sampler2, lightUv / 16, 0);
}
