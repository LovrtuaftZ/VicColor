package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.slf4j.Logger;

/** Phase 6 性能统计：剔除率、间接绘制、显存占用。 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuPerformanceMonitor {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long LOG_INTERVAL_MS = 10_000L;

    private static long lastLogMs;
    private static int lastScanned;
    private static int lastVisible;
    private static int lastCulled;
    private static int lastIndirectCount;
    private static long lastVramBytes;
    private static int framesSinceLog;

    private VicGpuPerformanceMonitor() {}

    static void recordCull(int scanned, int visible, int culled) {
        lastScanned = scanned;
        lastVisible = visible;
        lastCulled = culled;
        framesSinceLog++;
        maybeLog();
    }

    static void recordIndirectDraw(int instanceCount) {
        lastIndirectCount = instanceCount;
    }

    static void recordVramUsage(long bytes) {
        lastVramBytes = bytes;
    }

    static void recordFrameRendered(int totalInstances) {
        lastVisible = totalInstances;
    }

    private static void maybeLog() {
        if (!VicGpuComputeConfig.enablePerfLogging()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastLogMs < LOG_INTERVAL_MS) {
            return;
        }
        lastLogMs = now;
        float cullPct = lastScanned > 0 ? (lastCulled * 100f / lastScanned) : 0f;
        LOGGER.info(
                "VicColor Phase6 perf ({} frames): scanned={} visible={} culled={} ({}%) indirect={} vram={}MB gpuCull={} indirectDraw={} irisHybrid={}",
                framesSinceLog,
                lastScanned,
                lastVisible,
                lastCulled,
                String.format("%.1f", cullPct),
                lastIndirectCount,
                lastVramBytes / (1024 * 1024),
                VicGpuCullPipeline.isRuntimeEnabled(),
                VicGpuComputeConfig.enableIndirectDraw(),
                VicGpuIrisRenderBridge.useHybridInstancing());
        framesSinceLog = 0;
    }

    public static int lastVisibleCount() {
        return lastVisible;
    }

    public static int lastCulledCount() {
        return lastCulled;
    }
}
