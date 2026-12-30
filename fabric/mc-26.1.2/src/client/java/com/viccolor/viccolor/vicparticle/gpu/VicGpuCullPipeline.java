// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL43;

/**
 * Phase 6 / P3：GPU 视锥剔除 + compact + indirect 零读回 draw。
 *
 * <p>按粒子类型过滤后写入 drawIndices SSBO；instanceCount 由 finalize compute 写入 indirect 缓冲。
 */
public final class VicGpuCullPipeline {

    private static VicGpuBoundCullProgram cullProgram;
    private static VicGpuCullFinalizeProgram finalizeProgram;
    private static boolean runtimeEnabled;

    private VicGpuCullPipeline() {}

    public static boolean isRuntimeEnabled() {
        return runtimeEnabled && cullProgram != null && cullProgram.isValid();
    }

    public static boolean shouldRunCull() {
        return isRuntimeEnabled()
                && finalizeProgram != null
                && finalizeProgram.isValid()
                && VicGpuComputeConfig.useFrustumCull();
    }

    public static void initShaders(net.minecraft.server.packs.resources.ResourceProvider provider) {
        if (!VicGpuComputeConfig.enableGpuCull() || !VicGpuGlCapabilities.isComputeSupported()) {
            destroy();
            return;
        }
        cullProgram = VicGpuBoundCullProgram.load(provider);
        finalizeProgram = VicGpuCullFinalizeProgram.load(provider);
        runtimeEnabled =
                cullProgram != null
                        && cullProgram.isValid()
                        && finalizeProgram != null
                        && finalizeProgram.isValid();
    }

    public static void clear() {
        destroy();
    }

    private static void destroy() {
        if (cullProgram != null) {
            cullProgram.destroy();
            cullProgram = null;
        }
        if (finalizeProgram != null) {
            finalizeProgram.destroy();
            finalizeProgram = null;
        }
        runtimeEnabled = false;
    }

    /**
     * 对指定粒子类型执行 GPU 视锥剔除 + finalize indirect。
     *
     * @return {@code true} 表示 cull 已执行，draw 应使用 indirect（若已启用）
     */
    public static boolean cullForParticleType(
            net.minecraft.core.particles.SimpleParticleType particleType,
            int activeSlots,
            int drawCandidateCount,
            net.minecraft.client.Camera camera,
            Matrix4f projection,
            Matrix4f modelView) {
        if (!shouldRunCull() || activeSlots <= 0 || drawCandidateCount <= 0) {
            return false;
        }
        if (VicGpuAttributeCullPipeline.shouldBypassFrustumCull(drawCandidateCount)) {
            return false;
        }

        VicGpuParticleSsbo ssbo = VicGpuParticleSimPool.ssbo();
        ssbo.resetVisibleCounter();
        ssbo.resetIndirectDrawCommand();
        ssbo.clearDrawIndices(activeSlots);

        float[] clipFlat = VicGpuFrustum.clipMatrixFlat(projection, modelView);
        int typeFilter = particleType.toString().hashCode();

        cullProgram.bind();
        ssbo.bindForCull();
        cullProgram.setActiveCount(activeSlots);
        cullProgram.setParticleTypeFilter(typeFilter);
        cullProgram.setCameraPos(
                VicGpuGlCompat.camX(camera), VicGpuGlCompat.camY(camera), VicGpuGlCompat.camZ(camera));
        cullProgram.setClipMatrix(clipFlat);

        int groups = (activeSlots + 63) / 64;
        GL43.glDispatchCompute(groups, 1, 1);
        GL43.glMemoryBarrier(
                GL43.GL_SHADER_STORAGE_BARRIER_BIT | GL43.GL_ATOMIC_COUNTER_BARRIER_BIT);

        cullProgram.unbind();
        ssbo.unbindAll();

        ssbo.bindForFinalize();
        finalizeProgram.dispatch();
        GL43.glMemoryBarrier(GL43.GL_COMMAND_BARRIER_BIT);
        ssbo.unbindAll();

        int visible = ssbo.readVisibleCountForStats();
        int scanned = activeSlots;
        int culled = Math.max(0, scanned - visible);
        VicGpuPerformanceMonitor.recordCull(scanned, visible, culled);
        VicGpuPerformanceMonitor.recordIndirectDraw(
                VicGpuComputeConfig.enableIndirectDraw() ? visible : 0);

        return true;
    }
}
