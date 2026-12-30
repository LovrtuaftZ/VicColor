// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import com.viccolor.viccolor.scriptengine.RefreshPointCloud;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.lwjgl.opengl.GL43;

/** P5：Refresh 模板 SSBO → compute 变换 → 实例 SSBO → VBO copy。 */
public final class VicRefreshGpuTransformPipeline {

    private static VicRefreshBoundTransformProgram program;
    private static int outputSsbo = -1;
    private static int outputCapacityInstances;
    private static boolean runtimeEnabled;

    private VicRefreshGpuTransformPipeline() {}

    public static boolean isRuntimeEnabled() {
        return runtimeEnabled && program != null && program.isValid();
    }

    public static boolean canUse() {
        return VicGpuComputeConfig.enableRefreshGpuTransform()
                && VicGpuComputeConfig.enableCompute()
                && VicGpuGlCapabilities.isComputeSupported()
                && isRuntimeEnabled();
    }

    public static void initShaders(ResourceProvider provider) {
        if (!VicGpuComputeConfig.enableCompute() || !VicGpuGlCapabilities.isComputeSupported()) {
            clear();
            return;
        }
        program = VicRefreshBoundTransformProgram.load(provider);
        runtimeEnabled = program.isValid();
    }

    public static void clear() {
        if (program != null) {
            program.destroy();
            program = null;
        }
        destroyOutputBuffer();
        runtimeEnabled = false;
    }

    public static void shrinkAfterClear() {
        if (outputCapacityInstances <= 4096) {
            return;
        }
        destroyOutputBuffer();
    }

    public static void shrinkToFit(int requiredInstances) {
        int headroom = Math.max(512, requiredInstances >> 2);
        int target = Math.max(4096, requiredInstances + headroom);
        if (outputCapacityInstances <= target) {
            return;
        }
        destroyOutputBuffer();
    }

    public static boolean hasPeakOutputBuffer() {
        return outputCapacityInstances > 4096;
    }

    public static long estimatedVramBytes() {
        long bytes = 0L;
        if (outputSsbo >= 0 && outputCapacityInstances > 0) {
            bytes += (long) outputCapacityInstances * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        }
        return bytes;
    }

    /**
     * 将单朵点云变换写入 bucket 输出 SSBO 的 {@code outputBaseIndex} 段。
     *
     * @return 写入点数（与模板点数相同；alpha=0 槽位保留为空）
     */
    public static int dispatchCloud(
            RefreshPointCloud cloud,
            double originX,
            double originY,
            double originZ,
            double angleY,
            double camX,
            double camY,
            double camZ,
            float baseQuadSize,
            int outputBaseIndex,
            int stride) {
        if (!canUse() || cloud == null || !cloud.isGpuTemplateReady()) {
            return 0;
        }
        int templateCount = cloud.gpuPointCount();
        if (templateCount <= 0) {
            return 0;
        }
        int safeStride = Math.max(1, stride);
        int outputCount = VicRefreshDecimation.decimatedCount(templateCount, safeStride);
        if (outputCount <= 0) {
            return 0;
        }
        ensureOutputCapacity(outputBaseIndex + outputCount);

        double cos = Math.cos(angleY);
        double sin = Math.sin(angleY);
        int fullBright = LightTexture.FULL_BRIGHT;
        int blockLight = fullBright & 0xFFFF;
        int skyLight = (fullBright >>> 16) & 0xFFFF;

        program.bind();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 0, cloud.gpuTemplateSsbo());
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 1, outputSsbo);
        program.setDispatchParams(
                outputCount,
                outputBaseIndex,
                safeStride,
                templateCount,
                originX,
                originY,
                originZ,
                cos,
                sin,
                camX,
                camY,
                camZ,
                baseQuadSize,
                blockLight,
                skyLight);
        int groups = (outputCount + 63) / 64;
        GL43.glDispatchCompute(groups, 1, 1);
        GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);
        VicGpuSyncAudit.onRefreshMemoryBarrier();
        program.unbind();
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 0, 0);
        GL43.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 1, 0);
        return outputCount;
    }

    public static int outputSsboId() {
        ensureOutputBufferExists();
        return outputSsbo;
    }

    private static void ensureOutputBufferExists() {
        if (outputSsbo < 0) {
            outputSsbo = GL43.glGenBuffers();
            outputCapacityInstances = 0;
        }
    }

    private static void ensureOutputCapacity(int requiredInstances) {
        ensureOutputBufferExists();
        if (requiredInstances <= outputCapacityInstances) {
            return;
        }
        int newCap = Math.max(requiredInstances, outputCapacityInstances + (outputCapacityInstances >> 1) + 4096);
        long projected =
                VicGpuMemoryManager.estimateTotalVramBytes()
                        - estimatedVramBytes()
                        + (long) newCap * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        VicGpuMemoryManager.beforeBufferGrowth(projected);
        long bytes = (long) newCap * VicGpuInstanceBuffer.INSTANCE_STRIDE;
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, outputSsbo);
        GL43.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, bytes, GL43.GL_DYNAMIC_DRAW);
        GlStateManager._glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        outputCapacityInstances = newCap;
    }

    private static void destroyOutputBuffer() {
        if (outputSsbo >= 0) {
            GL43.glDeleteBuffers(outputSsbo);
            outputSsbo = -1;
        }
        outputCapacityInstances = 0;
    }
}
