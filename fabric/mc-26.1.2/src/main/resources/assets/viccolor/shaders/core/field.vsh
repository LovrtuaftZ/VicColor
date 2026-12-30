#version 330
// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt

layout(std140) uniform Projection {
    mat4 ProjMat;
};

// 11 vec4s. The matrix maps normalized field coordinates to camera space.
layout(std140) uniform Field {
    mat4 Placement;
    ivec4 Ids;
    vec4 Motion;
    vec4 Appearance;
    vec4 Primary;
    vec4 Accent;
    vec4 Aura;
    vec4 Surface;
};

out vec2 local;
flat out vec3 core;
flat out vec3 halo;
flat out vec2 profile;

const float TAU = 6.283185307179586;

uint hash32(uint x) {
    x ^= x >> 16u;
    x *= 0x7feb352du;
    x ^= x >> 15u;
    x *= 0x846ca68bu;
    return x ^ (x >> 16u);
}
float unit(uint h) { return float(h >> 8u) * (1.0/16777216.0); }

void main() {
    int ordinal = gl_InstanceID * 256 + (gl_VertexID >> 2);
    if (ordinal >= Ids.z) {
        gl_Position = vec4(2.,2.,2.,1.);
        return;
    }
    int mode = Ids.x;
    uint h = hash32(uint(ordinal * Ids.w) ^ uint(Ids.y));
    float u = unit(h);
    float v = unit(hash32(h + 0x9e3779b9u));
    float w = 2. * unit(hash32(h + 0x632be5abu)) - 1.;
    float arms = Motion.x, turns = Motion.y, spin = Motion.z, flow = Motion.w;
    float arm = TAU * floor(unit(hash32(h + 0x85157af5u)) * arms) / arms;
    float m = 2.*v-1., fuzz = Appearance.x;
    float a = 0., r = 0., d, shade;
    vec2 xy = vec2(0.);
    // Modes and seed sequence match FxField.sample. One branch per draw, uniform across all lanes.
    if (mode == 0) {
        r = .84*sqrt(u) + .16*u*u;
        a = arm + spin + TAU*turns*(1.-r)*(1.-r) + .28*sin(flow + 5.*r) + fuzz*m*(.32+2.8*abs(w));
        d = w*(.82-.63*r) + .14*sin(a*2.+flow);
        shade = r+.19*m;
    } else if (mode == 1) {
        r = .265+.735*u*u;
        a = arm+spin+turns*TAU*u+flow*(1.-.18*u)+m*fuzz*2.;
        d = .78*w*u+.21*cos(a+flow);
        shade = .25+.75*u+.17*m;
    } else if (mode == 2) {
        a = TAU*u+spin;
        float b = arm+turns*TAU*u+flow+fuzz*m;
        r = .72+.24*cos(b)+.09*fuzz*w;
        d = sin(b)*.9+fuzz*w*.11;
        shade = .5+.5*sin(b+a);
    } else if (mode == 3) {
        float lat = .5*TAU*u;
        a = arm+spin+TAU*turns*u+.28*sin(flow+lat*4.)+fuzz*m;
        r = sin(lat)*(.98+fuzz*w*.07);
        d = cos(lat);
        shade = .5+.46*cos(lat*3.+arm+flow*.28);
    } else if (mode == 4) {
        float b = arm+TAU*turns*u+flow+fuzz*w;
        r = .58+.23*sin(10.*u+flow)+.14*m*fuzz;
        xy = vec2(cos(b)*r, 2.*u-1.);
        d = sin(b)*r;
        shade = u+.18*m;
    } else if (mode == 5) {
        float b = TAU*turns*u+flow+arm*.15;
        xy = vec2(2.*u-1.,.32*sin(b)+.72*v*v-.32+.12*fuzz*w);
        d = .54*cos(b)+.39*cos(arm);
        shade = v+.15*w;
    } else if (mode == 6) {
        float b = TAU*turns*u+flow;
        float wave = sin(TAU*.5*u);
        r = .50+(.46+.07*sin(b))*wave*v+fuzz*w*.06;
        a = arm+spin+(u-.5)*TAU/arms+.19*sin(b)+.12*fuzz*m;
        d = .8*w*wave+.15*cos(b);
        shade = .2+1.6*(r-.48)+.12*w;
    } else {
        float age = fract((flow+arm)/TAU+.16*u);
        r = (1.-(1.-age)*(1.-age))*(.53+.47*v);
        a = spin+arm+turns*.54*age+fuzz*m;
        d = w*r;
        r *= sqrt(1.-w*w);
        shade = age;
    }
    if (mode == 4 || mode == 5) {
        float c = cos(spin), s = sin(spin);
        xy = mat2(c,s,-s,c)*xy;
    } else {
        xy = r * vec2(cos(a),sin(a));
    }

    vec4 view = Placement * vec4(xy,d,1.);
    if (view.z >= -.025) {
        gl_Position = vec4(2.,2.,2.,1.);
        return;
    }
    float spark = v > .986 ? 2.25 : .65+.56*v;
    float px = -view.z * Appearance.z;
    float diameter = Appearance.y * spark;
    float weight = clamp(diameter / px, .13, 1.);
    float reach = .65 + min(3., 1.05*Surface.y*sqrt(Surface.x));
    float extent = min(reach * max(px,diameter), Surface.w * px);
    int corner = gl_VertexID & 3;
    vec2 axis = vec2(corner == 0 || corner == 3 ? -1.:1., corner < 2 ? -1.:1.);
    local = axis * reach;
    view.xy += axis * extent;
    gl_Position = ProjMat * view;

    vec4 pigment = mix(Primary,Accent,clamp(shade,0.,1.));
    float energy = Appearance.w * weight * (.35+.65*v) * pigment.a;
    if (mode == 0) energy *= (.38+.62*r)*min(1.,(1.-r)*6.);
    if (mode == 7) energy *= 1. - shade*shade;
    vec3 ink = Surface.z == 1. ? mix(pigment.rgb,vec3(1.),.43) : pigment.rgb;
    core = ink * energy;
    halo = pigment.rgb * Aura.rgb * (Aura.a * energy * .19 * Surface.x * (Surface.z == 1. ? 1.36:1.));
    profile = vec2(Surface.z, 3.7 / (reach * reach));
}
