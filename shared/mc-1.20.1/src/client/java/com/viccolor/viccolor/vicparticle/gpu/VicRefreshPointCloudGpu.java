// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import com.viccolor.viccolor.scriptengine.RefreshPointCloud;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryUtil;

/** P5：单朵 Refresh 点云模板 SSBO（capture 时一次性 upload）。 */
public final class VicRefreshPointCloudGpu {

    /** vec3 local + float sizeScale + vec4 rgba */
    static final int TEMPLATE_STRIDE = 32;

    private int templateSsbo = -1;
    private int pointCount;
    private ByteBuffer staging;

    public boolean isReady() {
        return templateSsbo >= 0 && pointCount > 0;
    }

    public int pointCount() {
        return pointCount;
    }

    public int templateSsbo() {
        return templateSsbo;
    }

    public long estimatedVramBytes() {
        if (!isReady()) {
            return 0L;
        }
        return (long) pointCount * TEMPLATE_STRIDE;
    }

    public void uploadTemplate(
            int count,
            double[] localX,
            double[] localY,
            double[] localZ,
            float[] colorsR,
            float[] colorsG,
            float[] colorsB,
            float[] colorsA,
            float[] sizeScales) {
        destroy();
        if (count <= 0) {
            return;
        }
        pointCount = count;
        int bytes = count * TEMPLATE_STRIDE;
        if (staging == null || staging.capacity() < bytes) {
            VicGpuDirectBufferPool.release(staging);
            staging = VicGpuDirectBufferPool.acquire(bytes);
            staging.order(ByteOrder.nativeOrder());
        }
        staging.clear();
        for (int index = 0; index < count; index++) {
            staging.putFloat((float) localX[index]);
            staging.putFloat((float) localY[index]);
            staging.putFloat((float) localZ[index]);
            staging.putFloat(sizeScales[index]);
            staging.putFloat(colorsR[index]);
            staging.putFloat(colorsG[index]);
            staging.putFloat(colorsB[index]);
            staging.putFloat(colorsA[index]);
        }
        staging.flip();

        templateSsbo = GL43.glGenBuffers();
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, templateSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, staging, GL43.GL_STATIC_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    public void destroy() {
        if (templateSsbo >= 0) {
            GL43.glDeleteBuffers(templateSsbo);
            templateSsbo = -1;
        }
        pointCount = 0;
        VicGpuDirectBufferPool.release(staging);
        staging = null;
    }

    public void shrinkToInitial() {
        destroy();
    }

    static void destroyStaging() {
        // no-op holder for future pool
    }
}
