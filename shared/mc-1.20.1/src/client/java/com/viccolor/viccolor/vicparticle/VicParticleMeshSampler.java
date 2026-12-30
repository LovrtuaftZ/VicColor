// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * 面积加权三角面采样（对齐 color_pointcloud_exporter {@code sampler.sample_mesh_points}）。
 */
public final class VicParticleMeshSampler {

    private static final float[] WHITE = {1f, 1f, 1f, 1f};

    private VicParticleMeshSampler() {}

    public static List<VicParticlePointDisplayPostProcess.RawPoint> sample(
            VicParticleObjParser.ParsedObj mesh, int densityStep, int maxPoints) {
        List<double[]> verts = mesh.vertices();
        List<VicParticleObjParser.Triangle> tris = mesh.triangles();
        if (verts.isEmpty() || tris.isEmpty()) {
            return List.of();
        }

        int triCount = tris.size();
        double[] areas = new double[triCount];
        double totalArea = 0d;
        for (int i = 0; i < triCount; i++) {
            VicParticleObjParser.Triangle t = tris.get(i);
            double[] a = verts.get(t.v0());
            double[] b = verts.get(t.v1());
            double[] c = verts.get(t.v2());
            double ax = b[0] - a[0];
            double ay = b[1] - a[1];
            double az = b[2] - a[2];
            double bx = c[0] - a[0];
            double by = c[1] - a[1];
            double bz = c[2] - a[2];
            double cx = ay * bz - az * by;
            double cy = az * bx - ax * bz;
            double cz = ax * by - ay * bx;
            double area = 0.5d * Math.sqrt(cx * cx + cy * cy + cz * cz);
            areas[i] = area;
            totalArea += area;
        }
        if (totalArea <= 0d) {
            return List.of();
        }

        double density = Math.max(1, densityStep);
        int targetCount = Math.max(1, (int) (totalArea * density * 10.0d));
        if (maxPoints > 0 && targetCount > maxPoints) {
            targetCount = maxPoints;
        }

        int[] perTri = new int[triCount];
        int assigned = 0;
        for (int i = 0; i < triCount; i++) {
            perTri[i] = (int) Math.floor(areas[i] * (targetCount / totalArea));
            assigned += perTri[i];
        }
        int deficit = targetCount - assigned;
        if (deficit > 0) {
            Random rng = new Random(0L);
            double[] remainder = new double[triCount];
            double remSum = 0d;
            for (int i = 0; i < triCount; i++) {
                remainder[i] = areas[i] * (targetCount / totalArea) - perTri[i];
                remSum += remainder[i];
            }
            for (int d = 0; d < deficit; d++) {
                double pick = rng.nextDouble() * (remSum > 0 ? remSum : triCount);
                double acc = 0d;
                int chosen = triCount - 1;
                for (int i = 0; i < triCount; i++) {
                    acc += remSum > 0 ? remainder[i] : 1d;
                    if (pick <= acc) {
                        chosen = i;
                        break;
                    }
                }
                perTri[chosen]++;
            }
        }

        Map<String, BufferedImage> texCache = loadTextures(mesh.materialTextures());
        List<VicParticlePointDisplayPostProcess.RawPoint> out = new ArrayList<>(targetCount);
        Random rng = new Random(0L);

        for (int ti = 0; ti < triCount; ti++) {
            int count = perTri[ti];
            if (count <= 0) {
                continue;
            }
            VicParticleObjParser.Triangle t = tris.get(ti);
            double[] p0 = verts.get(t.v0());
            double[] p1 = verts.get(t.v1());
            double[] p2 = verts.get(t.v2());
            float[] fallback = mesh.materialDiffuse().getOrDefault(t.material(), WHITE);
            BufferedImage tex = texCache.get(t.material());
            List<double[]> meshUvs = mesh.uvs();
            boolean hasUv =
                    tex != null
                            && !meshUvs.isEmpty()
                            && t.uv0() >= 0
                            && t.uv1() >= 0
                            && t.uv2() >= 0;

            for (int s = 0; s < count; s++) {
                double r1 = rng.nextDouble();
                double r2 = rng.nextDouble();
                double sqrtR1 = Math.sqrt(r1);
                double w0 = 1.0d - sqrtR1;
                double w1 = sqrtR1 * (1.0d - r2);
                double w2 = sqrtR1 * r2;
                double x = p0[0] * w0 + p1[0] * w1 + p2[0] * w2;
                double y = p0[1] * w0 + p1[1] * w1 + p2[1] * w2;
                double z = p0[2] * w0 + p1[2] * w1 + p2[2] * w2;

                float r = fallback[0];
                float g = fallback[1];
                float b = fallback[2];
                float a = fallback.length > 3 ? fallback[3] : 1f;
                if (hasUv) {
                    double[] uv0 = meshUvs.get(t.uv0());
                    double[] uv1 = meshUvs.get(t.uv1());
                    double[] uv2 = meshUvs.get(t.uv2());
                    double u = uv0[0] * w0 + uv1[0] * w1 + uv2[0] * w2;
                    double v = uv0[1] * w0 + uv1[1] * w1 + uv2[1] * w2;
                    u = u - Math.floor(u);
                    v = v - Math.floor(v);
                    int px = Math.min(tex.getWidth() - 1, Math.max(0, (int) (u * tex.getWidth())));
                    int py = Math.min(tex.getHeight() - 1, Math.max(0, (int) (v * tex.getHeight())));
                    int rgb = tex.getRGB(px, py);
                    r = ((rgb >> 16) & 0xFF) / 255f;
                    g = ((rgb >> 8) & 0xFF) / 255f;
                    b = (rgb & 0xFF) / 255f;
                    a = ((rgb >> 24) & 0xFF) / 255f;
                    if (a == 0f) {
                        a = 1f;
                    }
                }
                out.add(new VicParticlePointDisplayPostProcess.RawPoint(x, y, z, r, g, b, a));
            }
        }
        return out;
    }

    private static Map<String, BufferedImage> loadTextures(Map<String, java.nio.file.Path> paths) {
        Map<String, BufferedImage> cache = new java.util.HashMap<>();
        for (Map.Entry<String, java.nio.file.Path> e : paths.entrySet()) {
            try {
                BufferedImage img = ImageIO.read(e.getValue().toFile());
                if (img != null) {
                    cache.put(e.getKey(), img);
                }
            } catch (Exception ignored) {
                // 贴图可选
            }
        }
        return cache;
    }
}
