// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteBinding;
import org.joml.Matrix3f;

/** Shared view-space billboards and ribbons for both the world and the studio viewport. */
final class FxMesh {
    @FunctionalInterface
    interface Sink {
        void vertex(float x, float y, float z, float u, float v, int color);

        default void sprite(float left, float bottom, float right, float top, float z,
                            float u0, float v0, float u1, float v1, int color) {
            vertex(left, bottom, z, u0, v1, color);
            vertex(right, bottom, z, u1, v1, color);
            vertex(right, top, z, u1, v0, color);
            vertex(left, top, z, u0, v0, color);
        }

        default void segment(float ax, float ay, float az, float bx, float by, float bz,
                             float x0, float y0, float x1, float y1, float u, float v0, float v1, int c0, int c1, boolean connected) {
            vertex(ax - x0, ay - y0, az, u, v0, c0);
            vertex(bx - x1, by - y1, bz, u, v0, c1);
            vertex(bx + x1, by + y1, bz, u, v1, c1);
            vertex(ax + x0, ay + y0, az, u, v1, c0);
        }

        default void band(Draw d, int i, int tile, float gain, boolean connected) {
            boolean halo = tile == FxAtlas.SHEEN;
            float u = FxAtlas.u(tile), v = FxAtlas.v(tile);
            // Previous left, current left, current right, previous right. No camera-facing expansion.
            for (int j = 0; j < 4; j++) {
                int k = i - (j == 0 ? 3 : j == 1 ? 1 : j == 2 ? 0 : 2);
                vertex(d.x[k], d.y[k], d.z[k], u + DU * (d.frame.index[k] / 65535f),
                        v + DV * d.frame.size[k], d.color(k, gain, halo));
            }
        }
    }
    static final float DU = FxAtlas.DU - 2 * FxAtlas.INSET_U, DV = FxAtlas.DV - 2 * FxAtlas.INSET_V;
    private final Draw draw = new Draw();
    private VicGpuParticleSpriteBinding rod;
    private Sink out;
    private int quads, tip;

    void prepare(FxFrame f, FxScene.Layer layer, double x, double y, double z, Matrix3f basis, boolean facing,
                 float pixelScale, VicGpuParticleSpriteBinding rod) {
        this.rod = rod;
        draw.prepare(f, layer, x, y, z, basis, facing, pixelScale);
    }

    void release() { draw.frame = null; out = null; rod = null; }

    int primitives() { return draw.primitives; }

    int emit(Sink sink, boolean light) {
        out = sink;
        quads = 0;
        Draw d = draw;
        if (!light && d.frame.veilOpacity > 0) {
            int color = 0x00071227 | (Math.round(d.frame.veilOpacity * 255) << 24);
            for (int j = 0; j < 4; j++) {
                float u = FxAtlas.u(FxAtlas.VEIL) + (j == 0 || j == 3 ? 0 : DU);
                float v = FxAtlas.v(FxAtlas.VEIL) + (j < 2 ? DV : 0);
                out.vertex(d.veil[3*j], d.veil[3*j + 1], d.veil[3*j + 2], u, v, color);
            }
            quads++;
        }
        boolean core = light == d.add;
        boolean halo = light && d.glow > 0;
        if (!core && !halo) return quads;
        FxFrame f = d.frame;
        int group = 0, end = 0, previousBand = -1, previousLine = -1;
        float pointGain = 0, glow = 0, density = 1;
        boolean pointHalo = false;
        for (int i = 0; i < f.count(); i++) {
            if (i == end) {
                previousLine = previousBand = -1;
                end = f.groupEnd(group);
                glow = Math.min(6, d.baseGlow * f.groupGain(group));
                density = d.density == 1 ? 1 : Math.min(1, d.density / Math.max(.001f, f.groupCoverage(group)));
                pointGain = .49f * glow * density;
                pointHalo = halo && pointGain * (d.surface == 1 ? 1.36f : 1) * 255 >= .5f;
                group++;
            }
            if (f.kind[i] == FxFrame.POINT) {
                if (d.z[i] > -.025f || f.alpha[i] <= 0 || f.size[i] <= 0) continue;
                if (pointHalo) sprite(d, i, FxAtlas.HALO, d.spread * (2.9f + .48f * glow), pointGain);
                if (core) sprite(d, i, d.tile, 1, d.add ? density : 1);
            } else if (f.kind[i] == FxFrame.LINE && (d.z[i] < -.025f || d.z[i - 1] < -.025f)) {
                boolean joined = previousLine == i - 1 && !(core && halo);
                if (halo) previousLine = ribbon(d, i, FxAtlas.SOFT, d.spread * (3.9f + glow), .39f * glow, joined);
                if (core) previousLine = ribbon(d, i, FxAtlas.TRAIL + d.surface, 1, 1, joined);
            } else if (f.kind[i] == FxFrame.BAND && (d.z[i] < -.025f || d.z[i-1] < -.025f
                    || d.z[i-2] < -.025f || d.z[i-3] < -.025f)) {
                boolean connected = i == previousBand + 2 && f.kind[i-1] == FxFrame.EDGE && !(core && halo);
                if (halo) { out.band(d, i, FxAtlas.SHEEN, .36f * glow, connected); quads++; }
                if (core) { out.band(d, i, FxAtlas.FABRIC + d.surface, 1, connected); quads++; }
                previousBand = i;
            }
        }
        return quads;
    }

    private void sprite(Draw d, int i, int tile, float scale, float gain) {
        float r = .5f * scale * d.frame.size[i];
        float x = d.x[i], y = d.y[i], z = d.z[i];
        int color = d.color(i, gain, tile == FxAtlas.HALO);
        if ((color >>> 24) == 0) return;
        float ulo = FxAtlas.u(tile), uhi = ulo + DU;
        float vlo = FxAtlas.v(tile), vhi = vlo + DV;
        if (rod != null) {
            ulo = rod.u0(); uhi = rod.u1(); vlo = rod.v0(); vhi = rod.v1();
        }
        out.sprite(x - r, y - r, x + r, y + r, z, ulo, vlo, uhi, vhi, color);
        quads++;
    }

    private int ribbon(Draw d, int i, int tile, float scale, float gain, boolean joined) {
        int k = i - 1;
        int c0 = joined ? tip : d.color(k, gain * d.coverage[k], tile == FxAtlas.SOFT);
        int c1 = d.color(i, gain * d.coverage[i], tile == FxAtlas.SOFT);
        if (((c0 | c1) >>> 24) == 0) return -1;
        tip = c1;
        float u = FxAtlas.u(tile) + .5f * DU;
        float v0 = FxAtlas.v(tile), v1 = v0 + DV;
        float x0 = d.sx[k] * scale, y0 = d.sy[k] * scale, x1 = d.sx[i] * scale, y1 = d.sy[i] * scale;
        out.segment(d.x[k], d.y[k], d.z[k], d.x[i], d.y[i], d.z[i],
                x0, y0, x1, y1, u, v0, v1, c0, c1, joined);
        quads++;
        return i;
    }

    // The glass finish applies the same 43% white tint to every channel. Preserve
    // FxFrame.mix rounding, including half-way values, without doing it per vertex.
    private static final int[] GLASS = new int[256];
    static {
        for (int i = 0; i < GLASS.length; i++) GLASS[i] = FxFrame.mix(i, 255, .43);
    }

    static int glass(int color) {
        return (color & 0xff000000) | (GLASS[(color >>> 16) & 255] << 16)
                | (GLASS[(color >>> 8) & 255] << 8) | GLASS[color & 255];
    }

    static int rgba(FxFrame f, int i, float gain) {
        return (Math.min(255, Math.round(255 * f.alpha[i] * gain)) << 24) | (f.color[i] & 0xffffff);
    }

    /** Shared adjacent normals eliminate cracks. Compute them once for both the core and its halo. */
    static final class Draw {
        FxFrame frame;
        boolean add;
        float baseGlow, glow, density, spread;
        int tile, surface, aura, primitives;
        int color(int i, float gain, boolean halo) {
            if (halo) {
                if (surface == 1) gain *= 1.36f;
                return aura == -1 ? rgba(frame, i, gain)
                        : FxAnimation.tint(rgba(frame, i, gain * (aura >>> 24) / 255f), aura);
            }
            int core = rgba(frame, i, gain);
            return surface == 1 ? glass(core) : core;
        }
        float[] x = new float[0], y, z, sx, sy, coverage;
        final float[] veil = new float[12];
        private final float[] left = new float[3], right = new float[3];

        void prepare(FxFrame f, FxScene.Layer layer, double ax, double ay, double az, Matrix3f m, boolean facing, float pixelScale) {
            frame = f;
            baseGlow = layer.glow; add = layer.add; glow = Math.min(6, layer.glow * f.gain); tile = layer.tile;
            density = layer.density;
            surface = layer.surface; aura = layer.aura; spread = layer.spread;
            // A depth-tested falloff in the actual plane of the portal retains chroma against a bright sky.
            if (f.veilOpacity > 0) {
                String plane = layer.plan.layer().spec().get("plane");
                for (int i = 0; i < 4; i++) {
                    float u = (i == 0 || i == 3 ? -1 : 1) * f.veilRadius;
                    float v = (i < 2 ? -1 : 1) * f.veilRadius;
                    float dx = plane.equals("yz") ? f.veilDepth : u;
                    float dy = plane.equals("yz") ? u : plane.equals("xz") ? f.veilDepth : v;
                    float dz = plane.equals("yz") || plane.equals("xz") ? v : f.veilDepth;
                    float a = dx, b = dy, c = dz;
                    dx = (float) f.pose.x(a, b, c);
                    dy = (float) f.pose.y(a, b, c);
                    dz = (float) f.pose.z(a, b, c);
                    veil[3*i] = (float) (ax + (facing ? dx : m.m00*dx + m.m10*dy + m.m20*dz));
                    veil[3*i + 1] = (float) (ay + (facing ? dy : m.m01*dx + m.m11*dy + m.m21*dz));
                    veil[3*i + 2] = (float) (az + (facing ? dz : m.m02*dx + m.m12*dy + m.m22*dz));
                }
            }
            int n = f.count();
            if (x.length < n) {
                int size = Math.max(n, Math.max(64, x.length * 2));
                x = new float[size]; y = new float[size]; z = new float[size];
                sx = new float[size]; sy = new float[size]; coverage = new float[size];
            }
            boolean strip = false;
            int auxiliary = 0;
            for (int i = 0; i < n; i++) {
                double dx = f.x[i], dy = f.y[i], dz = f.z[i];
                x[i] = (float) (ax + (facing ? dx : m.m00*dx + m.m10*dy + m.m20*dz));
                y[i] = (float) (ay + (facing ? dy : m.m01*dx + m.m11*dy + m.m21*dz));
                z[i] = (float) (az + (facing ? dz : m.m02*dx + m.m12*dy + m.m22*dz));
                byte kind = f.kind[i];
                strip |= kind == FxFrame.LINE || kind == FxFrame.MOVE;
                if (kind == FxFrame.MOVE || kind == FxFrame.EDGE) auxiliary++;
            }
            // MOVE and EDGE only carry path or cross-section data. They never emit a quad.
            primitives = n - auxiliary;
            if (!strip) return;
            boolean smooth = layer.plan.path() != null;
            float reach = smooth ? (float) layer.plan.layer().spec().number("width") * (1.3f + glow * .52f) : 0;
            for (int i = 0; i < n; i++) {
                if (f.kind[i] != FxFrame.LINE && f.kind[i] != FxFrame.MOVE) continue;
                int a = f.kind[i] == FxFrame.LINE ? i - 1 : i;
                int b = i + 1 < n && f.kind[i + 1] == FxFrame.LINE ? i + 1 : i;
                float dx = x[b] * -z[a] + x[a] * z[b];
                float dy = y[b] * -z[a] + y[a] * z[b];
                if (smooth) {
                    // A tick boundary can be almost coincident with a distance sample. Derive
                    // the two shared edges from equal distances along the path, not adjacent indices.
                    along(i, -1, reach, left);
                    along(i, 1, reach, right);
                    dx = right[0] * -left[2] + left[0] * right[2];
                    dy = right[1] * -left[2] + left[1] * right[2];
                }
                double length = Math.sqrt(dx*dx + dy*dy);
                // Cover a physical pixel instead of blinking a subpixel filament on and off.
                float width = Math.max(f.size[i], -z[i] * pixelScale);
                coverage[i] = width > 0 ? (float) Math.sqrt(f.size[i] / width) : 0;
                float scale = length < 1e-8 ? 0 : (float) (.5 * width / length);
                sx[i] = -dy * scale;
                sy[i] = dx * scale;
            }
        }

        private void along(int i, int step, float distance, float[] result) {
            for (int j = 0; j < 48; j++) {
                int next = i + step;
                if (next < 0 || next >= frame.count() || frame.kind[Math.max(i, next)] != FxFrame.LINE) break;
                float dx = x[next] - x[i], dy = y[next] - y[i], dz = z[next] - z[i];
                float length = (float) Math.sqrt(dx*dx + dy*dy + dz*dz);
                if (length > distance) {
                    float f = distance / length;
                    result[0] = x[i] + dx*f;
                    result[1] = y[i] + dy*f;
                    result[2] = z[i] + dz*f;
                    return;
                }
                distance -= length;
                i = next;
            }
            result[0] = x[i]; result[1] = y[i]; result[2] = z[i];
        }
    }
}
