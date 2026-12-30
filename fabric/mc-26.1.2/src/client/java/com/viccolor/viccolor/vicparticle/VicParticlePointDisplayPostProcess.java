// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.ArrayList;
import java.util.List;

/** 点云 / 网格采样共用的坐标变换与抽稀。 */
public final class VicParticlePointDisplayPostProcess {

    private static final int MAX_POINTS = 2_000_000;

    private VicParticlePointDisplayPostProcess() {}

    public record RawPoint(double x, double y, double z, float r, float g, float b, float a) {}

    public static List<VicParticleModelSample> fromRawPoints(
            List<RawPoint> raw, double modelScale, int pointStep, int maxPoints) {
        if (raw.isEmpty()) {
            return List.of();
        }

        double scale = modelScale == 0d ? 1d : modelScale;
        int step = Math.max(1, pointStep);
        int cap = maxPoints > 0 ? maxPoints : MAX_POINTS;

        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;

        for (RawPoint p : raw) {
            double[] mc = blenderToMinecraft(p.x * scale, p.y * scale, p.z * scale);
            minX = Math.min(minX, mc[0]);
            minY = Math.min(minY, mc[1]);
            minZ = Math.min(minZ, mc[2]);
            maxX = Math.max(maxX, mc[0]);
            maxY = Math.max(maxY, mc[1]);
            maxZ = Math.max(maxZ, mc[2]);
        }
        double cx = (minX + maxX) * 0.5d;
        double cy = (minY + maxY) * 0.5d;
        double cz = (minZ + maxZ) * 0.5d;

        int total = raw.size();
        int outCount = (total + step - 1) / step;
        if (outCount > cap) {
            outCount = cap;
        }
        List<VicParticleModelSample> out = new ArrayList<>(outCount);
        int sampleIndex = 0;
        for (int i = 0; i < total && out.size() < cap; i += step) {
            RawPoint p = raw.get(i);
            double[] mc = blenderToMinecraft(p.x * scale, p.y * scale, p.z * scale);
            double lx = mc[0] - cx;
            double ly = mc[1] - cy;
            double lz = mc[2] - cz;
            double pathProgress = total > 1 ? (double) i / (double) (total - 1) : 0d;
            out.add(
                    new VicParticleModelSample(
                            lx,
                            ly,
                            lz,
                            p.r,
                            p.g,
                            p.b,
                            p.a,
                            sampleIndex,
                            pathProgress));
            sampleIndex++;
        }
        return out;
    }

    /**
     * 图像像素坐标 → 粒子局部坐标（竖直 XY 平面，中心在原点；不经 Blender 轴变换）。
     */
    public static List<VicParticleModelSample> fromImageRawPoints(
            List<RawPoint> raw, double modelScale, int pointStep, int maxPoints) {
        if (raw.isEmpty()) {
            return List.of();
        }

        double scale = modelScale == 0d ? 1d : modelScale;
        int step = Math.max(1, pointStep);
        int cap = maxPoints > 0 ? maxPoints : MAX_POINTS;

        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;

        for (RawPoint p : raw) {
            double lx = p.x * scale;
            double ly = p.y * scale;
            double lz = p.z * scale;
            minX = Math.min(minX, lx);
            minY = Math.min(minY, ly);
            minZ = Math.min(minZ, lz);
            maxX = Math.max(maxX, lx);
            maxY = Math.max(maxY, ly);
            maxZ = Math.max(maxZ, lz);
        }
        double cx = (minX + maxX) * 0.5d;
        double cy = (minY + maxY) * 0.5d;
        double cz = (minZ + maxZ) * 0.5d;

        int total = raw.size();
        int outCount = (total + step - 1) / step;
        if (outCount > cap) {
            outCount = cap;
        }
        List<VicParticleModelSample> out = new ArrayList<>(outCount);
        int sampleIndex = 0;
        for (int i = 0; i < total && out.size() < cap; i += step) {
            RawPoint p = raw.get(i);
            double lx = p.x * scale - cx;
            double ly = p.y * scale - cy;
            double lz = p.z * scale - cz;
            double pathProgress = total > 1 ? (double) i / (double) (total - 1) : 0d;
            out.add(
                    new VicParticleModelSample(
                            lx,
                            ly,
                            lz,
                            p.r,
                            p.g,
                            p.b,
                            p.a,
                            sampleIndex,
                            pathProgress));
            sampleIndex++;
        }
        return out;
    }

    /** Blender 导出坐标 → Minecraft（Y 向上）：X 保持，Y←Z，Z←-Y。 */
    public static double[] blenderToMinecraft(double x, double y, double z) {
        return new double[] {x, z, -y};
    }
}
