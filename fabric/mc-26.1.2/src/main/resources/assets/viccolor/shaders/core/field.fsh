#version 330
// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt

in vec2 local;
flat in vec3 core;
flat in vec3 halo;
flat in vec2 profile;
out vec4 fragColor;

void main() {
    float r2 = dot(local,local);
    float body = exp2(-12.*r2);
    if (profile.x == 2.) {
        float edge = r2 - .17;
        body = .33*body + .64*exp2(-175.*edge*edge);
    } else if (profile.x == 3.) {
        body = .37*exp2(-5.*r2);
    }
    float bloom = max(0.,exp2(-profile.y*r2)-.077);
    // The built-in premultiplied GUI blit discards zero-alpha texels. Keep one alpha
    // step on covered pixels in the studio. The world pipeline preserves destination alpha.
    fragColor = vec4(core * body + halo * bloom, 1./255.);
}
