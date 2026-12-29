package com.viccolor.viccolor.vicparticle.gpu;

import org.joml.Matrix4f;
import org.joml.Vector4f;

/** 从视图/投影矩阵提取 6 个视锥平面（内法线朝内）。 */
final class VicGpuFrustum {

    private static final Vector4f[] PLANES = new Vector4f[6];
    private static final float[] PLANE_FLAT = new float[24];

    static {
        for (int i = 0; i < 6; i++) {
            PLANES[i] = new Vector4f();
        }
    }

    private VicGpuFrustum() {}

    /** 返回长度 24 的 float 数组（6×vec4），供 GL uniform 上传。 */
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

    /** CPU 侧球体视锥测试（Legacy / Iris 回退路径）。 */
    static boolean isSphereVisible(double wx, double wy, double wz, float radius, Matrix4f projection, Matrix4f modelView) {
        planesFromMatrices(projection, modelView);
        for (int i = 0; i < 6; i++) {
            Vector4f p = PLANES[i];
            float dist = p.x * (float) wx + p.y * (float) wy + p.z * (float) wz + p.w;
            if (dist < -radius) {
                return false;
            }
        }
        return true;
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
