// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.scriptengine.RefreshParticleStore;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/** P4 W4-A + P5-2：clear 后 shrink；超 {@code vram_budget_mb} 时按需 evict 峰值缓冲 / 远距 Refresh GPU 模板。 */
public final class VicGpuMemoryManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean shrinkScheduled;

    private VicGpuMemoryManager() {}

    /**
     * 在粒子逻辑清空后调用（仍须有 OpenGL 上下文）。释放 SSBO / instance VBO / triple-buffer /
     * cull 缓冲至初始容量，保留已编译 shader。
     */
    public static void shrinkAfterClear() {
        if (!VicGpuComputeConfig.enableGpuShrinkOnClear()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return;
        }
        try {
            shrinkAfterClearUnsafe();
        } catch (RuntimeException ex) {
            LOGGER.warn("VicColor GPU: shrink after clear failed (ignored)", ex);
        }
    }

    /**
     * 将 shrink 推迟到下一渲染帧，避免混场 clear+重载 时在命令处理路径同步 glDeleteBuffers 卡帧。
     */
    public static void scheduleShrinkAfterClear() {
        if (!VicGpuComputeConfig.enableGpuShrinkOnClear()) {
            return;
        }
        if (!hasPeakBuffersToRelease()) {
            return;
        }
        if (shrinkScheduled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        shrinkScheduled = true;
        mc.execute(
                () -> {
                    shrinkScheduled = false;
                    shrinkAfterClear();
                });
    }

    static boolean hasPeakBuffersToRelease() {
        if (VicGpuParticleSimPool.hasPeakGpuBuffers()) {
            return true;
        }
        VicGpuInstancedDrawer billboardDrawer = VicGpuShaderClientSetup.drawer();
        if (billboardDrawer != null && billboardDrawer.hasPeakInstanceCapacity()) {
            return true;
        }
        VicRefreshInstancedDrawer refreshDrawer = VicGpuShaderClientSetup.refreshDrawer();
        if (refreshDrawer != null && refreshDrawer.hasPeakInstanceCapacity()) {
            return true;
        }
        if (VicGpuAttributeCullPipeline.hasPeakBuffers()) {
            return true;
        }
        if (VicRefreshGpuTransformPipeline.hasPeakOutputBuffer()) {
            return true;
        }
        return RefreshParticleStore.getInstance().hasPeakGpuBuffers();
    }

    /** P5-2：汇总 Sim SSBO + Refresh 模板/输出 + Billboard/Refresh 实例 VBO + attribute cull SSBO。 */
    public static long estimateTotalVramBytes() {
        long bytes = VicGpuParticleSimPool.ssbo().estimatedVramBytes(VicGpuParticleSimPool.highWaterMark());
        bytes += RefreshParticleStore.getInstance().estimatedGpuVramBytes();
        bytes += VicRefreshGpuTransformPipeline.estimatedVramBytes();
        VicGpuInstancedDrawer billboardDrawer = VicGpuShaderClientSetup.drawer();
        if (billboardDrawer != null) {
            bytes += billboardDrawer.estimatedVramBytes();
        }
        VicRefreshInstancedDrawer refreshDrawer = VicGpuShaderClientSetup.refreshDrawer();
        if (refreshDrawer != null) {
            bytes += refreshDrawer.estimatedVramBytes();
        }
        bytes += VicGpuAttributeCullPipeline.estimatedVramBytes();
        return bytes;
    }

    /** 渲染帧末：超预算 evict + 刷新 perf {@code vram=}。 */
    public static void endFrameVramSync(int liveBillboard, int liveRefreshPoints) {
        evictIfOverBudget(liveBillboard, liveRefreshPoints);
        VicGpuPerformanceMonitor.recordVramUsage(estimateTotalVramBytes());
    }

    /** 缓冲扩容前：若预计总量超预算则尝试 evict（仍不足则允许扩容，由 maxSlots 等硬顶兜底）。 */
    public static void beforeBufferGrowth(long projectedTotalBytes) {
        if (projectedTotalBytes <= VicGpuComputeConfig.vramBudgetBytes()) {
            return;
        }
        evictIfOverBudget(
                VicGpuPerformanceMonitor.lastBillboardCount(),
                VicGpuPerformanceMonitor.lastRefreshPointCount());
    }

    private static void evictIfOverBudget(int liveBillboard, int liveRefreshPoints) {
        long budget = VicGpuComputeConfig.vramBudgetBytes();
        long before = estimateTotalVramBytes();
        if (before <= budget) {
            return;
        }

        int evictedRefresh = RefreshParticleStore.getInstance().evictFrozenGpuTemplates();
        int reclaimedSlots = VicGpuParticleSimPool.compactDeadSlots();
        shrinkPeakBuffersToFit(liveBillboard, liveRefreshPoints);

        long after = estimateTotalVramBytes();
        if (after > budget) {
            shrinkPeakBuffersAggressive();
            after = estimateTotalVramBytes();
        }

        if (after < before
                && (VicGpuComputeConfig.debug() || VicGpuComputeConfig.enablePerfLogging())) {
            LOGGER.info(
                    "VicColor GPU: vram evict {}MB -> {}MB (budget {}MB; refreshGpu={} simSlots={})",
                    before / (1024 * 1024),
                    after / (1024 * 1024),
                    budget / (1024 * 1024),
                    evictedRefresh,
                    reclaimedSlots);
        }
    }

    private static void shrinkPeakBuffersToFit(int liveBillboard, int liveRefreshPoints) {
        VicGpuInstancedDrawer billboardDrawer = VicGpuShaderClientSetup.drawer();
        if (billboardDrawer != null) {
            billboardDrawer.shrinkToFit(liveBillboard);
        }
        VicRefreshInstancedDrawer refreshDrawer = VicGpuShaderClientSetup.refreshDrawer();
        if (refreshDrawer != null) {
            refreshDrawer.shrinkToFit(liveRefreshPoints);
        }
        VicGpuAttributeCullPipeline.shrinkToFit(Math.max(liveBillboard, liveRefreshPoints));
        VicRefreshGpuTransformPipeline.shrinkToFit(liveRefreshPoints);
    }

    private static void shrinkPeakBuffersAggressive() {
        VicGpuInstancedDrawer billboardDrawer = VicGpuShaderClientSetup.drawer();
        if (billboardDrawer != null && billboardDrawer.hasPeakInstanceCapacity()) {
            billboardDrawer.shrinkInstanceBuffers();
        }
        VicRefreshInstancedDrawer refreshDrawer = VicGpuShaderClientSetup.refreshDrawer();
        if (refreshDrawer != null && refreshDrawer.hasPeakInstanceCapacity()) {
            refreshDrawer.shrinkInstanceBuffers();
        }
        if (VicGpuAttributeCullPipeline.hasPeakBuffers()) {
            VicGpuAttributeCullPipeline.shrinkAfterClear();
        }
        if (VicRefreshGpuTransformPipeline.hasPeakOutputBuffer()) {
            VicRefreshGpuTransformPipeline.shrinkAfterClear();
        }
    }

    private static void shrinkAfterClearUnsafe() {
        if (!hasPeakBuffersToRelease()) {
            VicGpuDirectBufferPool.clear();
            VicGpuPerformanceMonitor.recordVramUsage(estimateTotalVramBytes());
            return;
        }

        VicGpuParticleSimPool.shrinkAfterClear();
        VicGpuDirectBufferPool.clear();
        VicGpuBufferStorage.invalidatePersistentBindings();

        VicGpuInstancedDrawer billboardDrawer = VicGpuShaderClientSetup.drawer();
        if (billboardDrawer != null) {
            billboardDrawer.shrinkInstanceBuffers();
        }
        VicRefreshInstancedDrawer refreshDrawer = VicGpuShaderClientSetup.refreshDrawer();
        if (refreshDrawer != null) {
            refreshDrawer.shrinkInstanceBuffers();
        }
        VicGpuAttributeCullPipeline.shrinkAfterClear();
        VicRefreshGpuTransformPipeline.shrinkAfterClear();
        RefreshParticleStore.getInstance().shrinkGpuAfterClear();

        VicGpuPerformanceMonitor.recordVramUsage(estimateTotalVramBytes());

        if (VicGpuComputeConfig.debug() || VicGpuComputeConfig.enablePerfLogging()) {
            LOGGER.info("VicColor GPU: shrink after clear (SSBO/instance/cull/triple-buffer released)");
        }
    }
}
