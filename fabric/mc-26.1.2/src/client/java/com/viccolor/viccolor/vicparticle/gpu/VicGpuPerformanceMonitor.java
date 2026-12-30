// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** P0 性能统计：剔除、Refresh/Billboard 路径、分段耗时。 */
public final class VicGpuPerformanceMonitor {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long LOG_INTERVAL_MS = 10_000L;

    public enum RefreshPath {
        NONE("none"),
        REFRESH_BUFFER("refresh-buffer"),
        REFRESH_INSTANCED("refresh-instanced"),
        REFRESH_IRIS_INSTANCED("refresh-iris-instanced"),
        REFRESH_GPU("refresh-gpu"),
        REFRESH_IRIS_GPU("refresh-iris-gpu"),
        REFRESH_FALLBACK("refresh-fallback");

        private final String id;

        RefreshPath(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    public enum BillboardPath {
        NONE("none"),
        QUAD_STATE("quad-state"),
        SSBO("ssbo"),
        ATTRIBUTE("attribute-instanced"),
        IRIS_ATTRIBUTE("iris-instanced"),
        LEGACY("legacy");

        private final String id;

        BillboardPath(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    private static long lastLogMs;
    private static int framesSinceLog;

    private static int lastScanned;
    private static int lastVisible;
    private static int lastCulled;
    private static int lastIndirectCount;
    private static long lastVramBytes;

    private static RefreshPath lastRefreshPath = RefreshPath.NONE;
    private static BillboardPath lastBillboardPath = BillboardPath.NONE;
    private static int lastRefreshPointCount;
    private static int lastBillboardCount;
    private static double lastCpuTickMs;
    private static double lastWorkerPackMs;
    private static double lastRefreshPackMs;
    private static double lastRefreshUploadMs;
    private static double lastRefreshDrawMs;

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

    public static void recordCpuTickMs(double millis) {
        lastCpuTickMs = millis;
    }

    public static void recordWorkerPackMs(double millis) {
        lastWorkerPackMs = millis;
    }

    public static void recordRefreshFrame(
            RefreshPath path,
            int pointCount,
            double packMs,
            double uploadMs,
            double drawMs) {
        lastRefreshPath = path != null ? path : RefreshPath.NONE;
        lastRefreshPointCount = pointCount;
        lastRefreshPackMs = packMs;
        lastRefreshUploadMs = uploadMs;
        lastRefreshDrawMs = drawMs;
        framesSinceLog++;
        maybeLog();
    }

    public static void recordBillboardFrame(BillboardPath path, int instanceCount) {
        lastBillboardPath = path != null ? path : BillboardPath.NONE;
        lastBillboardCount = instanceCount;
        framesSinceLog++;
        maybeLog();
    }

    /**
     * 同一帧的 billboard 统计。剔除包含 LOD 跳过和透明隐藏，提交数不代表最终可见像素。
     * Refresh 由提取桥单独统计，并在两路采样完成后统一触发日志。
     */
    static void recordQuadFrame(int alive, int submitted) {
        lastBillboardPath = BillboardPath.QUAD_STATE;
        lastScanned = alive;
        lastCulled = alive - submitted;
        lastVisible = submitted;
        lastBillboardCount = submitted;
        lastIndirectCount = 0;
    }

    static void resetFrameStats() {
        lastBillboardPath = BillboardPath.NONE;
        lastRefreshPath = RefreshPath.NONE;
        lastScanned = lastCulled = lastVisible = lastIndirectCount = 0;
        lastBillboardCount = lastRefreshPointCount = 0;
    }

    private static void maybeLog() {
        if (!shouldEmitPerfLog()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastLogMs < LOG_INTERVAL_MS) {
            return;
        }
        lastLogMs = now;

        if (lastBillboardPath == BillboardPath.QUAD_STATE) {
            if (lastScanned > 0 || lastRefreshPointCount > 0) {
                LOGGER.info(
                        "VicColor perf: route=quad-state billboard alive={} culled={} submitted={} refresh={} cpuTick={}ms",
                        lastScanned,
                        lastCulled,
                        lastBillboardCount,
                        lastRefreshPointCount,
                        formatMs(lastCpuTickMs));
            }
            framesSinceLog = 0;
            return;
        }

        if (lastScanned > 0 || lastCulled > 0) {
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
        }

        if (lastRefreshPointCount > 0 || lastBillboardCount > 0 || lastCpuTickMs > 0.0) {
            String cullSuffix =
                    lastScanned > 0
                            ? String.format(
                                    " visible=%d culled=%d indirect=%d",
                                    lastVisible, lastCulled, lastIndirectCount)
                            : "";
            String lodSuffix =
                    VicGpuComputeConfig.enableEffectLod()
                            ? String.format(
                                    " lodSim=%d lodFrozen=%d",
                                    VicEffectLodGate.lastSimOnlyEmitterCount(),
                                    VicEffectLodGate.lastFrozenEmitterCount())
                            : "";
            LOGGER.info(
                    "VicColor perf: refresh={}pt path={} pack={}ms upload={}ms draw={}ms pmb={} triple={} | billboard={} path={} | cpuTick={}ms workerPack={}ms route={}{}{}",
                    lastRefreshPointCount,
                    lastRefreshPath.id(),
                    formatMs(lastRefreshPackMs),
                    formatMs(lastRefreshUploadMs),
                    formatMs(lastRefreshDrawMs),
                    VicGpuBufferStorage.isPersistentUsable(),
                    VicGpuComputeConfig.enableTripleBuffer()
                            && VicGpuBufferStorage.isPersistentUsable(),
                    lastBillboardCount,
                    lastBillboardPath.id(),
                    formatMs(lastCpuTickMs),
                    formatMs(lastWorkerPackMs),
                    resolvePerfRoute(),
                    cullSuffix,
                    lodSuffix);
        }

        framesSinceLog = 0;
    }

    private static String resolvePerfRoute() {
        if (!VicGpuShaderPackCompat.isShaderPackInUse()) {
            return "post-world";
        }
        if (lastBillboardPath == BillboardPath.LEGACY
                || lastRefreshPath == RefreshPath.REFRESH_BUFFER
                || lastRefreshPath == RefreshPath.REFRESH_FALLBACK) {
            return "particle-engine";
        }
        if (VicGpuRenderRouting.useIrisInstancedPass()) {
            return "iris-instanced-particle";
        }
        return "iris-legacy-particle";
    }

    private static boolean shouldEmitPerfLog() {
        return VicGpuComputeConfig.enablePerfLogging() || VicGpuComputeConfig.debug();
    }

    private static String formatMs(double millis) {
        return String.format("%.2f", millis);
    }

    public static int lastScannedCount() {
        return lastScanned;
    }

    public static int lastVisibleCount() {
        return lastVisible;
    }

    public static int lastCulledCount() {
        return lastCulled;
    }

    public static int lastIndirectCount() {
        return lastIndirectCount;
    }

    public static RefreshPath lastRefreshPath() {
        return lastRefreshPath;
    }

    public static BillboardPath lastBillboardPath() {
        return lastBillboardPath;
    }

    public static int lastRefreshPointCount() {
        return lastRefreshPointCount;
    }

    public static int lastBillboardCount() {
        return lastBillboardCount;
    }

    public static long lastVramBytes() {
        return lastVramBytes;
    }

    public static double lastCpuTickMs() {
        return lastCpuTickMs;
    }
}
