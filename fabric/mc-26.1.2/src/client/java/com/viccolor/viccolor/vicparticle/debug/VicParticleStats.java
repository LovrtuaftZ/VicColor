// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.debug;

import com.viccolor.viccolor.scriptengine.ParticleRuntime;
import com.viccolor.viccolor.scriptengine.RefreshParticleStore;
import com.viccolor.viccolor.scriptengine.ScriptEmitterManager;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuPerformanceMonitor;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuPerformanceMonitor.BillboardPath;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuPerformanceMonitor.RefreshPath;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuRenderRouting;
import java.util.ArrayList;
import java.util.List;

/** 聚合 VicColor 粒子存活数与上一帧 GPU 绘制统计（供 HUD / 命令输出）。 */
public final class VicParticleStats {

    public record Snapshot(
            int singles,
            int shapeParticles,
            int shapeGroups,
            int textGroups,
            int modelGroups,
            int scriptSimulated,
            int refreshPoints,
            int refreshClouds,
            int scriptEmitters,
            int refreshDrawn,
            RefreshPath refreshPath,
            int billboardDrawn,
            BillboardPath billboardPath,
            double cpuTickMs,
            String renderRoute,
            boolean frustumCull,
            int cullScanned,
            int cullVisible,
            int cullCulled,
            int cullIndirect) {}

    private VicParticleStats() {}

    public static Snapshot collect() {
        RefreshParticleStore refreshStore = RefreshParticleStore.getInstance();
        String route =
                VicGpuRenderRouting.usePostWorldCompositePass()
                        ? "post-world"
                        : "particle-engine";
        return new Snapshot(
                VicParticleManager.liveSingleCount(),
                VicParticleManager.liveGroupedParticleCount(),
                VicParticleManager.liveShapeGroupCount(),
                VicParticleManager.liveTextGroupCount(),
                VicParticleManager.liveModelGroupCount(),
                ParticleRuntime.getInstance().liveCount(),
                refreshStore.liveCount(),
                refreshStore.cloudCount(),
                ScriptEmitterManager.getInstance().view().size(),
                VicGpuPerformanceMonitor.lastRefreshPointCount(),
                VicGpuPerformanceMonitor.lastRefreshPath(),
                VicGpuPerformanceMonitor.lastBillboardCount(),
                VicGpuPerformanceMonitor.lastBillboardPath(),
                VicGpuPerformanceMonitor.lastCpuTickMs(),
                route,
                VicGpuComputeConfig.useFrustumCull(),
                VicGpuPerformanceMonitor.lastScannedCount(),
                VicGpuPerformanceMonitor.lastVisibleCount(),
                VicGpuPerformanceMonitor.lastCulledCount(),
                VicGpuPerformanceMonitor.lastIndirectCount());
    }

    public static List<String> formatLines(Snapshot stats) {
        List<String> lines = new ArrayList<>(8);
        lines.add("VicColor particles");
        lines.add(
                String.format(
                        " alive: single=%d grouped=%d (shape=%d text=%d model=%d)",
                        stats.singles(),
                        stats.shapeParticles(),
                        stats.shapeGroups(),
                        stats.textGroups(),
                        stats.modelGroups()));
        lines.add(
                String.format(
                        " script: simulated=%d refresh=%d (%d clouds) emitters=%d",
                        stats.scriptSimulated(),
                        stats.refreshPoints(),
                        stats.refreshClouds(),
                        stats.scriptEmitters()));
        lines.add(
                String.format(
                        " frame: refresh=%d %s | billboard=%d %s",
                        stats.refreshDrawn(),
                        stats.refreshPath().id(),
                        stats.billboardDrawn(),
                        stats.billboardPath().id()));
        lines.add(
                String.format(
                        " cpuTick=%.2fms route=%s",
                        stats.cpuTickMs(), stats.renderRoute()));
        if (stats.billboardPath() == VicGpuPerformanceMonitor.BillboardPath.QUAD_STATE) {
            lines.add(String.format(
                    " quads: alive=%d skipped=%d submitted=%d",
                    stats.cullScanned(), stats.cullCulled(), stats.cullVisible()));
        } else if (stats.frustumCull()) {
            lines.add(
                    String.format(
                            " cull: on visible=%d culled=%d indirect=%d (scanned=%d)",
                            stats.cullVisible(),
                            stats.cullCulled(),
                            stats.cullIndirect(),
                            stats.cullScanned()));
        } else {
            lines.add(
                    String.format(
                            " cull: off (gpuCull=%s frustumCullSodium=%s)",
                            VicGpuComputeConfig.enableGpuCull(),
                            VicGpuComputeConfig.enableFrustumCullSodium()));
        }
        return lines;
    }
}
