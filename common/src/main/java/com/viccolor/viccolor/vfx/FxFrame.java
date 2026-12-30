// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

/**
 * One layer's reusable local-space render data. A strip starts at MOVE, never at a stale slot.
 * No per-point objects or shared scratch buffers between instances.
 */
public final class FxFrame {
    public static final byte POINT = 0, MOVE = 1, LINE = 2, EDGE = 3, BAND = 4;
    public final double[] x, y, z, previousX, previousY, previousZ;
    public final float[] size, alpha;
    public final int[] color, index;
    public final byte[] kind;
    public float veilRadius, veilDepth, veilOpacity;
    public float gain = 1, coverage = 1;
    public final FxPose pose = new FxPose();
    private int count;
    private double extent = -1;
    private float thickness;
    // Staggered cues have independent animated glow and size at a given project time.
    private int groups;
    private int[] ends;
    private float[] gains, coverages;
    public int groupEnd(int i) { return groups == 0 ? count : ends[i]; }
    public float groupGain(int i) { return groups == 0 ? gain : gains[i]; }
    public float groupCoverage(int i) { return groups == 0 ? coverage : coverages[i]; }

    FxFrame(int capacity) {
        x = new double[capacity]; y = new double[capacity]; z = new double[capacity];
        previousX = new double[capacity]; previousY = new double[capacity]; previousZ = new double[capacity];
        size = new float[capacity]; alpha = new float[capacity];
        color = new int[capacity]; index = new int[capacity]; kind = new byte[capacity];
    }

    public int count() { return count; }
    void clear() { count = groups = 0; extent = -1; veilOpacity = 0; gain = coverage = 1; pose.reset(); }

    void append(FxFrame source, double dx, double dy, double dz, int parts) {
        int n = source.count;
        int off = count;
        if (off == 0) { gain = source.gain; coverage = source.coverage; }
        if (parts > 1) {
            if (ends == null || ends.length < parts) {
                ends = new int[parts]; gains = new float[parts]; coverages = new float[parts];
            }
            ends[groups] = off + n;
            gains[groups] = source.gain;
            coverages[groups++] = source.coverage;
            gain = Math.max(gain, source.gain);
        }
        for (int j = 0; j < n; j++) {
            int i = off + j;
            x[i] = source.x[j] + dx; y[i] = source.y[j] + dy; z[i] = source.z[j] + dz;
            previousX[i] = source.previousX[j] + dx;
            previousY[i] = source.previousY[j] + dy;
            previousZ[i] = source.previousZ[j] + dz;
        }
        System.arraycopy(source.kind, 0, kind, off, n);
        System.arraycopy(source.index, 0, index, off, n);
        System.arraycopy(source.color, 0, color, off, n);
        System.arraycopy(source.size, 0, size, off, n);
        System.arraycopy(source.alpha, 0, alpha, off, n);
        count = off + n;
    }

    /** Compute only for anchors outside the frustum. All channel transforms have already run. */
    public double bound(double margin, double distance, double pixelScale) {
        if (veilOpacity > 0) return Double.POSITIVE_INFINITY;
        if (extent < 0) {
            double squared = 0;
            thickness = 0;
            for (int i = 0; i < count; i++) {
                squared = Math.max(squared, x[i]*x[i] + y[i]*y[i] + z[i]*z[i]);
                if (kind[i] <= LINE) thickness = Math.max(thickness, size[i]);
            }
            extent = Math.sqrt(squared);
        }
        return extent + margin * Math.max(thickness, (Math.abs(distance) + extent) * pixelScale) + .05;
    }

    void point(int id, double x, double y, double z, double oldX, double oldY, double oldZ,
               double size, int color, double opacity) {
        int i = count;
        add(POINT, x, y, z, size, color, opacity);
        previousX[i] = oldX; previousY[i] = oldY; previousZ[i] = oldZ;
        index[i] = id;
    }

    void strip(boolean join, double x, double y, double z, double width, int color, double opacity) {
        int i = count;
        add(join ? LINE : MOVE, x, y, z, width, color, opacity);
        previousX[i] = x; previousY[i] = y; previousZ[i] = z;
        index[i] = i;
    }

    /** Two consecutive samples form a true 3D cross-section. BAND connects the previous pair. */
    void edge(boolean join, double x, double y, double z, double u, int color, double opacity) {
        int i = count;
        add(join ? BAND : EDGE, x, y, z, u, color, opacity);
        previousX[i] = x; previousY[i] = y; previousZ[i] = z;
        index[i] = i;
    }

    private void add(byte kind, double x, double y, double z, double width, int color, double opacity) {
        int i = count++;
        this.kind[i] = kind;
        this.x[i] = x; this.y[i] = y; this.z[i] = z;
        this.size[i] = (float) width;
        this.color[i] = color;
        this.alpha[i] = (float) (Math.max(0, Math.min(1, opacity)) * (color >>> 24) / 255);
    }

    public static int mix(int a, int b, double factor) {
        double t = Math.max(0, Math.min(1, factor));
        int color = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int av = (a >>> shift) & 255;
            int bv = (b >>> shift) & 255;
            color |= (int) (av + t * (bv - av) + .5) << shift;
        }
        return color;
    }
}
