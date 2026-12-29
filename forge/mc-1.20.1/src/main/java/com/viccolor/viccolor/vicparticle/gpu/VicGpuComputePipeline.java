package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleLifecycleBuckets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL43;

/** Phase 4/5：GPU Compute 更新粒子（字面量 + 编译后表达式），再同步回 Java 实例。 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuComputePipeline {

    private static boolean runtimeEnabled;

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
        runtimeEnabled = false;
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

        VicGpuParticleSimPool.uploadForCompute(activeSlots);

        int[] programIds = VicGpuParticleSimPool.collectActiveProgramIds();
        long worldTick = VicParticleManager.worldTick();
        int groups = (activeSlots + 63) / 64;

        for (int programId : programIds) {
            VicGpuBoundComputeProgram program = VicGpuComputeProgramCache.program(programId);
            if (program == null || !program.isValid()) {
                continue;
            }
            program.bind();
            VicGpuParticleSimPool.ssbo().bindForCompute();
            program.setActiveCount(activeSlots);
            program.setProgramId(programId);
            program.setWorldTick(worldTick);
            GL43.glDispatchCompute(groups, 1, 1);
            VicGpuParticleSimPool.ssbo().unbindAll();
            program.unbind();
        }

        GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);

        VicGpuParticleSimPool.ssbo().downloadParticleBuffer(activeSlots);
        syncAllGpuSingles(singles);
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
        }
    }
}
