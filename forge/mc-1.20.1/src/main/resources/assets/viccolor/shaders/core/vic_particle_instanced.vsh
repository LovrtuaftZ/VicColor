#version 150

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
    vec3 pos = InstanceCenter + BillboardMat * local;

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    vertexDistance = fog_distance(ModelViewMat, pos, FogShape);
    texCoord0 = UV0;
    vertexColor = InstanceColor * texelFetch(Sampler2, InstanceUV2 / 16, 0);
}
