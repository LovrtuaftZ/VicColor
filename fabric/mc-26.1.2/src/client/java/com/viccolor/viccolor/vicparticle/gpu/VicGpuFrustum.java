// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** 从视图/投影矩阵提取 6 个视锥平面（内法线朝内）。 */
final class VicGpuFrustum {

    private static final Vector4f[] PLANES = new Vector4f[6];
    private static final float[] PLANE_FLAT = new float[24];
    private static final float[] CLIP_FLAT = new float[16];
    private static final Matrix4f CLIP_SCRATCH = new Matrix4f();
    private static final Vector4f CLIP_POINT = new Vector4f();

    static {
        for (int i = 0; i < 6; i++) {
            PLANES[i] = new Vector4f();
        }
    }

    private VicGpuFrustum() {}

    /** {@code projection * modelView}，与 instanced VS 一致。 */
    static Matrix4f clipMatrix(Matrix4f projection, Matrix4f modelView) {
        return CLIP_SCRATCH.set(projection).mul(modelView);
    }

    static float[] clipMatrixFlat(Matrix4f projection, Matrix4f modelView) {
        clipMatrix(projection, modelView).get(CLIP_FLAT);
        return CLIP_FLAT;
    }

    /** 相机相对中心点是否在视锥内（与 VS clip 测试一致）。 */
    static boolean isCenterVisibleInClip(
            double cx, double cy, double cz, Matrix4f clipMat) {
        CLIP_POINT.set((float) cx, (float) cy, (float) cz, 1f);
        clipMat.transform(CLIP_POINT);
        if (CLIP_POINT.w <= 1e-4f) {
            return false;
        }
        return CLIP_POINT.x >= -CLIP_POINT.w
                && CLIP_POINT.x <= CLIP_POINT.w
                && CLIP_POINT.y >= -CLIP_POINT.w
                && CLIP_POINT.y <= CLIP_POINT.w
                && CLIP_POINT.z >= -CLIP_POINT.w
                && CLIP_POINT.z <= CLIP_POINT.w;
    }

    /**
     * 返回长度 24 的 float 数组（6×vec4），供 GL uniform 上传。
     *
     * <p>与 {@code ProjMat * ModelViewMat} 配套；测试点须为<strong>相机相对</strong>坐标
     *（与 attribute / SSBO instancing 的 {@code InstanceCenter = world - CameraPos} 一致）。
     */
    static float[] planesFromMatrices(Matrix4f projection, Matrix4f modelView) {
        Matrix4f clip = new Matrix4f(projection).mul(modelView);
        extractPlanes(clip);
        int offset = 0;
        for (int i = 0; i < 6; i++) {
            Vector4f p = PLANES[i];
            PLANE_FLAT[offset++] = p.x;
            PLANE_FLAT[offset++] = p.y;
            PLANE_FLAT[offset++] = p.z;
            PLANE_FLAT[offset++] = p.w;
        }
        return PLANE_FLAT;
    }

    /** CPU 侧球体视锥测试；{@code wx,wy,wz} 为相机相对坐标。 */
    static boolean isSphereVisible(
            double wx, double wy, double wz, float radius, Matrix4f projection, Matrix4f modelView) {
        Matrix4f clip = clipMatrix(projection, modelView);
        if (isCenterVisibleInClip(wx, wy, wz, clip)) {
            return true;
        }
        // 保守：大粒子用 clip.w 缩放半径做 margin
        CLIP_POINT.set((float) wx, (float) wy, (float) wz, 1f);
        clip.transform(CLIP_POINT);
        if (CLIP_POINT.w <= 1e-4f) {
            return false;
        }
        float margin = radius * 1.42f * Math.abs(CLIP_POINT.w);
        return CLIP_POINT.x >= -CLIP_POINT.w - margin
                && CLIP_POINT.x <= CLIP_POINT.w + margin
                && CLIP_POINT.y >= -CLIP_POINT.w - margin
                && CLIP_POINT.y <= CLIP_POINT.w + margin
                && CLIP_POINT.z >= -CLIP_POINT.w - margin
                && CLIP_POINT.z <= CLIP_POINT.w + margin;
    }

    static boolean isSphereVisible(
            double wx,
            double wy,
            double wz,
            float radius,
            Matrix4f projection,
            Matrix4f modelView,
            float partialTick,
            double xo,
            double yo,
            double zo) {
        double px = xo + (wx - xo) * partialTick;
        double py = yo + (wy - yo) * partialTick;
        double pz = zo + (wz - zo) * partialTick;
        return isSphereVisible(px, py, pz, radius, projection, modelView);
    }

    /**
     * CPU 视锥剔除且保持输入顺序（供半透明远→近排序路径使用）。
     *
     * <p>GPU attribute cull 的 {@code atomicAdd} 输出顺序不确定，会破坏 {@link
     * VicGpuDrawOrder#sortBackToFront} 后的混合顺序并导致闪烁。
     */
    static List<VicGpuParticleInstance> filterVisibleOrdered(
            List<VicGpuParticleInstance> instances,
            Camera camera,
            float partialTick,
            Matrix4f projection,
            Matrix4f modelView) {
        if (instances == null || instances.isEmpty()) {
            return instances;
        }
        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);
        List<VicGpuParticleInstance> out = new ArrayList<>(instances.size());
        int culled = 0;
        for (VicGpuParticleInstance inst : instances) {
            double px = inst.renderX(partialTick) - camX;
            double py = inst.renderY(partialTick) - camY;
            double pz = inst.renderZ(partialTick) - camZ;
            float radius = Math.max(inst.quadSize * 0.5f, 0.05f);
            if (isSphereVisible(px, py, pz, radius, projection, modelView)) {
                out.add(inst);
            } else {
                culled++;
            }
        }
        VicGpuPerformanceMonitor.recordCull(instances.size(), out.size(), culled);
        return out;
    }

    /** worker pack（8-float 实例）保序 CPU 视锥剔除。 */
    static int filterVisibleWorkerPackOrdered(
            float[] worldInstances,
            int[] packedLights,
            int count,
            Camera camera,
            Matrix4f projection,
            Matrix4f modelView) {
        if (worldInstances == null || count <= 0) {
            return 0;
        }
        double camX = VicGpuGlCompat.camX(camera);
        double camY = VicGpuGlCompat.camY(camera);
        double camZ = VicGpuGlCompat.camZ(camera);
        int write = 0;
        int culled = 0;
        for (int read = 0; read < count; read++) {
            int base = read * 8;
            double px = worldInstances[base] - camX;
            double py = worldInstances[base + 1] - camY;
            double pz = worldInstances[base + 2] - camZ;
            float radius = Math.max(worldInstances[base + 3] * 0.5f, 0.05f);
            if (isSphereVisible(px, py, pz, radius, projection, modelView)) {
                if (write != read) {
                    int dst = write * 8;
                    System.arraycopy(worldInstances, base, worldInstances, dst, 8);
                    packedLights[write] = packedLights[read];
                }
                write++;
            } else {
                culled++;
            }
        }
        VicGpuPerformanceMonitor.recordCull(count, write, culled);
        return write;
    }

    private static void extractPlanes(Matrix4f m) {
        setPlane(PLANES[0], m.m30() + m.m00(), m.m31() + m.m01(), m.m32() + m.m02(), m.m33() + m.m03());
        setPlane(PLANES[1], m.m30() - m.m00(), m.m31() - m.m01(), m.m32() - m.m02(), m.m33() - m.m03());
        setPlane(PLANES[2], m.m30() + m.m10(), m.m31() + m.m11(), m.m32() + m.m12(), m.m33() + m.m13());
        setPlane(PLANES[3], m.m30() - m.m10(), m.m31() - m.m11(), m.m32() - m.m12(), m.m33() - m.m13());
        setPlane(PLANES[4], m.m30() + m.m20(), m.m31() + m.m21(), m.m32() + m.m22(), m.m33() + m.m23());
        setPlane(PLANES[5], m.m30() - m.m20(), m.m31() - m.m21(), m.m32() - m.m22(), m.m33() - m.m23());
        for (int i = 0; i < 6; i++) {
            normalizePlane(PLANES[i]);
        }
    }

    private static void setPlane(Vector4f p, float x, float y, float z, float w) {
        p.x = x;
        p.y = y;
        p.z = z;
        p.w = w;
    }

    private static void normalizePlane(Vector4f p) {
        float len = (float) Math.sqrt(p.x * p.x + p.y * p.y + p.z * p.z);
        if (len > 1e-6f) {
            p.x /= len;
            p.y /= len;
            p.z /= len;
            p.w /= len;
        }
    }
}
