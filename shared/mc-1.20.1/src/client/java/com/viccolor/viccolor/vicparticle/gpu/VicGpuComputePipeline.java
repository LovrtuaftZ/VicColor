// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleLifecycleBuckets;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL43;

/** Phase 4/5：GPU Compute 更新粒子（字面量 + 编译后表达式），再同步回 Java 实例。 */
public final class VicGpuComputePipeline {

    private static boolean runtimeEnabled;
    private static int legacyDrawSyncSerial = -1;

    private VicGpuComputePipeline() {}

    public static boolean isRuntimeEnabled() {
        return runtimeEnabled;
    }

    public static void initShaders(net.minecraft.server.packs.resources.ResourceProvider provider) {
        if (!VicGpuComputeConfig.enableCompute()) {
            runtimeEnabled = false;
            return;
        }
        VicGpuComputeProgramCache.initLiteralProgram(provider);
        VicGpuBoundComputeProgram literal =
                VicGpuComputeProgramCache.program(
                        com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuSingleGpuProfile.LITERAL_PROGRAM_ID);
        runtimeEnabled = literal != null && literal.isValid();
    }

    public static void clear() {
        VicGpuComputeProgramCache.clear();
        VicGpuParticleSimPool.clearAll();
        VicGpuParticleSimPool.ssbo().destroy();
        VicGpuDirectBufferPool.clear();
        VicGpuSimReadbackAudit.reset();
        VicGpuSyncAudit.reset();
        runtimeEnabled = false;
        legacyDrawSyncSerial = -1;
    }

    /**
     * ClientTick END（await 异步 CPU tick 之后）：按程序分派 compute 并同步实例。
     */
    public static void tickEndAndSync(VicParticleLifecycleBuckets<SingleParticle> singles) {
        if (!isRuntimeEnabled()) {
            return;
        }
        int activeSlots = VicGpuParticleSimPool.highWaterMark();
        if (activeSlots <= 0) {
            return;
        }

        VicGpuParticleSimPool.compactDeadSlots();
        activeSlots = VicGpuParticleSimPool.highWaterMark();
        if (activeSlots <= 0) {
            return;
        }

        VicGpuParticleSimPool.uploadForCompute(activeSlots);

        int[] programIds = VicGpuParticleSimPool.collectActiveProgramIds();
        long worldTick = VicParticleManager.worldTick();
        int groups = (activeSlots + 63) / 64;

        for (int programId : programIds) {
            VicGpuBoundComputeProgram program = VicGpuComputeProgramCache.program(programId);
            if (program == null || !program.isValid()) {
                continue;
            }
            VicGpuGlDebugLabels.pushGroup("VicColor sim compute");
            try {
                program.bind();
                VicGpuParticleSimPool.ssbo().bindForCompute();
                program.setActiveCount(activeSlots);
                program.setProgramId(programId);
                program.setWorldTick(worldTick);
                GL43.glDispatchCompute(groups, 1, 1);
                VicGpuParticleSimPool.ssbo().unbindAll();
                program.unbind();
            } finally {
                VicGpuGlDebugLabels.popGroup();
            }
            GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);
            VicGpuSyncAudit.onSimMemoryBarrier();
            VicGpuParticleSimPool.ssbo().swapPingPongAfterCompute();
        }

        VicGpuSimReadbackAudit.onComputeDispatch(activeSlots);

        if (VicGpuComputeConfig.enableSimZeroReadback()) {
            if (VicGpuComputeConfig.useGpuSimSsboDrawPath()) {
                syncGpuSinglesLifecycleOnly(singles, worldTick);
            } else {
                // Iris Legacy：tick 末仅 lifecycle；位置 readback 推迟到 prepareClientRender（紧邻绘制，混场更稳）
                syncGpuSinglesLifecycleOnly(singles, worldTick);
            }
        } else {
            VicGpuParticleSimPool.ssbo().downloadParticleBuffer(activeSlots);
            syncAllGpuSingles(singles);
            VicGpuParticleSimPool.onGpuReadbackSynced();
        }
    }

    /**
     * P4-1：零读回路径 — draw 读 GPU SSBO；Java 侧仅按 spawn tick + lifetime 回收槽位，不同步位置/颜色。
     */
    private static void syncGpuSinglesLifecycleOnly(
            VicParticleLifecycleBuckets<SingleParticle> singles, long worldTick) {
        int count = singles.size();
        for (int i = 0; i < count; i++) {
            SingleParticle particle = singles.get(i);
            if (!particle.usesGpuSim()) {
                continue;
            }
            int slot = particle.gpuSimSlot();
            if (!VicGpuParticleSimPool.isSlotActive(slot)) {
                particle.releaseGpuSim();
                continue;
            }
            long age = worldTick - particle.gpuSimStartTick();
            if (age >= particle.instance().lifetime) {
                particle.instance().remove();
                particle.releaseGpuSim();
            }
        }
        VicGpuParticleSimPool.compactDeadSlots();
    }

    /**
     * Iris Legacy draw-sync：在绘制前 readback GPU sim 并同步 instance（每渲染帧一次）。
     * 较 tick END readback 更贴近绘制时刻，混场 awaitFrame 拉长时减少命令块 single 的空窗感。
     */
    public static void syncLegacyGpuSimBeforeDraw(VicParticleLifecycleBuckets<SingleParticle> singles) {
        if (!isRuntimeEnabled()
                || !VicGpuComputeConfig.enableSimZeroReadback()
                || VicGpuComputeConfig.useGpuSimSsboDrawPath()) {
            return;
        }
        int frameSerial = VicRenderFrameGuard.frameSerial();
        if (legacyDrawSyncSerial == frameSerial) {
            return;
        }
        legacyDrawSyncSerial = frameSerial;
        int activeSlots = VicGpuParticleSimPool.highWaterMark();
        if (activeSlots <= 0) {
            return;
        }
        GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);
        VicGpuSyncAudit.onSimMemoryBarrier();
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            GL11.glFinish();
        }
        VicGpuParticleSimPool.ssbo().downloadParticleBuffer(activeSlots);
        syncAllGpuSingles(singles);
        VicGpuParticleSimPool.onGpuReadbackSynced();
    }

    private static void syncAllGpuSingles(VicParticleLifecycleBuckets<SingleParticle> singles) {
        int count = singles.size();
        for (int i = 0; i < count; i++) {
            SingleParticle particle = singles.get(i);
            if (!particle.usesGpuSim()) {
                continue;
            }
            int slot = particle.gpuSimSlot();
            if (!VicGpuParticleSimPool.isSlotActive(slot)) {
                particle.releaseGpuSim();
                continue;
            }
            VicGpuParticleSimPool.syncSlotToInstance(slot, particle.instance());
            if (!particle.instance().isAlive()) {
                particle.releaseGpuSim();
            }
        }
        VicGpuParticleSimPool.compactDeadSlots();
    }

    /**
     * SSBO draw ↔ Iris Legacy 切换时：SSBO 路径不同步 instance 坐标，一切到 Legacy 会插值鬼畜；
     * 立即 readback GPU 并写回 instance / CPU staging。
     */
    public static void resyncLiveGpuSinglesAfterDrawPathChange(
            VicParticleLifecycleBuckets<SingleParticle> singles) {
        if (!isRuntimeEnabled()) {
            return;
        }
        int activeSlots = VicGpuParticleSimPool.highWaterMark();
        if (activeSlots <= 0) {
            return;
        }
        GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);
        VicGpuSyncAudit.onSimMemoryBarrier();
        GL11.glFinish();
        VicGpuParticleSimPool.ssbo().downloadParticleBuffer(activeSlots);
        syncAllGpuSingles(singles);
        VicGpuParticleSimPool.onGpuReadbackSynced();
    }
}
