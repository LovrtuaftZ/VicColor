// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;

/**
 * P4 RenderDoc / 零读回审计：记录 ping-pong binding 与 particle SSBO readback 次数。
 *
 * <p>GL 标记 / 周期 log：{@code debug=true} 或 {@code enable_sim_debug_audit=true}。  
 * binding 计数始终记录，供 {@code /viccolor gpu_audit} 查询。
 */
public final class VicGpuSimReadbackAudit {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long LOG_INTERVAL_MS = 10_000L;

    private static long lastLogMs;
    private static int framesSinceLog;

    private static int lastComputeReadBuffer = -1;
    private static int lastComputeWriteBuffer = -1;
    private static int lastDrawReadBuffer = -1;
    private static int lastReadIndex;
    private static int swapCount;
    private static int computeDispatchCount;
    private static int lastActiveSlots;

    private static long particleReadbackBytes;
    private static int particleReadbackCalls;
    private static int zeroReadbackViolations;
    /** Sodium / legacy attribute 路径上为 draw sync 而做的预期 readback。 */
    private static int drawSyncReadbackCalls;

    private VicGpuSimReadbackAudit() {}

    static boolean isActive() {
        return VicGpuComputeConfig.enableSimDebugAudit();
    }

    static void reset() {
        lastLogMs = 0L;
        framesSinceLog = 0;
        lastComputeReadBuffer = -1;
        lastComputeWriteBuffer = -1;
        lastDrawReadBuffer = -1;
        lastReadIndex = 0;
        swapCount = 0;
        computeDispatchCount = 0;
        lastActiveSlots = 0;
        particleReadbackBytes = 0L;
        particleReadbackCalls = 0;
        zeroReadbackViolations = 0;
        drawSyncReadbackCalls = 0;
    }

    static void onComputeBind(int readBuffer, int writeBuffer, int readIndex) {
        lastComputeReadBuffer = readBuffer;
        lastComputeWriteBuffer = writeBuffer;
        lastReadIndex = readIndex;
    }

    static void onComputeDispatch(int activeSlots) {
        computeDispatchCount++;
        lastActiveSlots = activeSlots;
        framesSinceLog++;
        maybeLogPeriodic();
    }

    static void onSwap(int readIndexAfterSwap) {
        swapCount++;
        lastReadIndex = readIndexAfterSwap;
    }

    static void onDrawBind(int readBuffer) {
        lastDrawReadBuffer = readBuffer;
    }

    static void onParticleReadback(int bytes) {
        if (bytes <= 0) {
            return;
        }
        particleReadbackCalls++;
        particleReadbackBytes += bytes;
        if (!VicGpuComputeConfig.enableSimZeroReadback()) {
            return;
        }
        if (VicGpuComputeConfig.useGpuSimSsboDrawPath()) {
            zeroReadbackViolations++;
            LOGGER.error(
                    "VicColor sim audit: particle SSBO readback {} B while zeroReadback=true (violation #{})",
                    bytes,
                    zeroReadbackViolations);
        } else {
            drawSyncReadbackCalls++;
        }
    }

    public static List<String> formatLines() {
        List<String> lines = new ArrayList<>(10);
        int gpuSimSingles = countGpuSimSingles();
        int highWater = VicGpuParticleSimPool.highWaterMark();
        lines.add("VicColor GPU sim audit");
        lines.add(
                String.format(
                        " config: zeroReadback=%s pingPong=%s gpuDrawSsbo=%s audit=%s",
                        VicGpuComputeConfig.enableSimZeroReadback(),
                        VicGpuComputeConfig.enableSimPingPong(),
                        VicGpuComputeConfig.enableGpuDrawSsboSample(),
                        isActive()));
        lines.add(
                String.format(
                        " sim: highWater=%d gpuSimSingles=%d liveSingles=%d dispatches=%d",
                        highWater,
                        gpuSimSingles,
                        VicParticleManager.liveSingleCount(),
                        computeDispatchCount));
        lines.add(
                String.format(
                        " pingPong: readIndex=%d swaps=%d computeRead=%d computeWrite=%d drawRead=%d",
                        lastReadIndex,
                        swapCount,
                        lastComputeReadBuffer,
                        lastComputeWriteBuffer,
                        lastDrawReadBuffer));
        lines.add(
                String.format(
                        " readback: calls=%d bytes=%d violations=%d drawSync=%d",
                        particleReadbackCalls, particleReadbackBytes, zeroReadbackViolations, drawSyncReadbackCalls));
        lines.add(
                String.format(
                        " bufferPool: hits=%d misses=%d pooled=%d floatHits=%d intHits=%d",
                        VicGpuDirectBufferPool.poolHits(),
                        VicGpuDirectBufferPool.poolMisses(),
                        VicGpuDirectBufferPool.pooledCount(),
                        VicGpuDirectBufferPool.floatPoolHits(),
                        VicGpuDirectBufferPool.intPoolHits()));
        lines.add(
                String.format(
                        " syncBarrier: sim=%d refresh=%d cull=%d",
                        VicGpuSyncAudit.simMemoryBarriers(),
                        VicGpuSyncAudit.refreshMemoryBarriers(),
                        VicGpuSyncAudit.cullMemoryBarriers()));
        lines.add(
                String.format(
                        " tripleFence: wait=%d immediate=%d timeout=%d",
                        VicGpuTripleBuffer.fenceWaitCount(),
                        VicGpuTripleBuffer.fenceImmediateCount(),
                        VicGpuTripleBuffer.fenceTimeoutCount()));
        if (VicGpuComputeConfig.enableSimPingPong() && gpuSimSingles > 0 && swapCount == 0) {
            lines.add(" WARN: GPU sim singles exist but no compute swap yet — wait ~1s and retry");
        }
        if (gpuSimSingles == 0 && VicParticleManager.liveSingleCount() > 0) {
            lines.add(" WARN: singles alive but none use GPU sim (check motion formula / GPU profile)");
        }
        if (VicGpuComputeConfig.enableSimPingPong()
                && lastComputeReadBuffer >= 0
                && lastComputeWriteBuffer >= 0
                && lastComputeReadBuffer == lastComputeWriteBuffer) {
            lines.add(" WARN: compute read/write same buffer (ping-pong broken?)");
        }
        if (VicGpuComputeConfig.enableSimZeroReadback()) {
            if (zeroReadbackViolations > 0) {
                lines.add(
                        " zeroReadback: FAIL (violation readback "
                                + zeroReadbackViolations
                                + " calls on SSBO draw path)");
            } else if (!VicGpuComputeConfig.useGpuSimSsboDrawPath() && drawSyncReadbackCalls > 0) {
                lines.add(
                        " zeroReadback: sim OK; draw-sync readback "
                                + drawSyncReadbackCalls
                                + " calls (Legacy attribute / Iris BufferBuilder path)");
            } else if (particleReadbackCalls == 0) {
                lines.add(" zeroReadback: OK (no particle SSBO glGetBufferSubData)");
            } else if (VicGpuComputeConfig.useGpuSimSsboDrawPath() && drawSyncReadbackCalls == 0) {
                lines.add(" zeroReadback: OK (SSBO draw path, drawSync=0)");
            }
        }
        if (VicGpuComputeConfig.enableSimPingPong()
                && swapCount > 0
                && lastComputeReadBuffer >= 0
                && lastComputeWriteBuffer >= 0
                && lastComputeReadBuffer != lastComputeWriteBuffer) {
            lines.add(" pingPong compute: OK (binding 0/4 use different buffers)");
        }
        if (VicGpuRenderRouting.usesQuadState()) {
            lines.add(" draw: quad-state (live Java instances, GPU simulation read back at tick end)");
        } else if (lastDrawReadBuffer >= 0
                && lastComputeWriteBuffer >= 0
                && lastDrawReadBuffer == lastComputeWriteBuffer) {
            lines.add(" pingPong draw: OK (draw reads post-compute write buffer)");
        } else if (lastDrawReadBuffer < 0 && swapCount > 0) {
            if (!VicGpuComputeConfig.useGpuSimSsboDrawPath()) {
                if (VicGpuComputeConfig.enableSimZeroReadback()) {
                    lines.add(" draw: attribute-instanced + draw-sync (SSBO draw unavailable)");
                } else {
                    lines.add(" draw: attribute-instanced + readback sync");
                }
            } else if (VicGpuComputeConfig.enableSimZeroReadback() && !VicGpuSsboInstancedShader.isReady()) {
                lines.add(" WARN: SSBO draw shader not loaded (check log / F3+T reload)");
            } else {
                lines.add(" draw: attribute-instanced (no SSBO bindForDraw yet)");
            }
        }
        return lines;
    }

    private static int countGpuSimSingles() {
        int count = 0;
        for (SingleParticle particle : VicParticleManager.singlesView()) {
            if (particle.usesGpuSim()) {
                count++;
            }
        }
        return count;
    }

    private static void maybeLogPeriodic() {
        if (!isActive() || framesSinceLog <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastLogMs < LOG_INTERVAL_MS) {
            return;
        }
        lastLogMs = now;
        framesSinceLog = 0;
        for (String line : formatLines()) {
            if (line.startsWith("VicColor")) {
                LOGGER.info(line);
            } else {
                LOGGER.info("  {}", line.trim());
            }
        }
    }
}
