package com.viccolor.viccolor.vicparticle.gpu;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL43;

/**
 * Phase 6：GPU 视锥剔除 + 绘制索引压实。
 *
 * <p>按粒子类型过滤后写入 drawIndices SSBO，并更新间接绘制参数中的 instanceCount。
 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuCullPipeline {

    private static VicGpuBoundCullProgram cullProgram;
    private static boolean runtimeEnabled;

    private VicGpuCullPipeline() {}

    public static boolean isRuntimeEnabled() {
        return runtimeEnabled && cullProgram != null && cullProgram.isValid();
    }

    public static void initShaders(net.minecraft.server.packs.resources.ResourceProvider provider) {
        if (!VicGpuComputeConfig.enableGpuCull() || !VicGpuGlCapabilities.isComputeSupported()) {
            destroy();
            return;
        }
        cullProgram = VicGpuBoundCullProgram.load(provider);
        runtimeEnabled = cullProgram != null && cullProgram.isValid();
    }

    public static void clear() {
        destroy();
    }

    private static void destroy() {
        if (cullProgram != null) {
            cullProgram.destroy();
            cullProgram = null;
        }
        runtimeEnabled = false;
    }

    /**
     * 对指定粒子类型执行 GPU 视锥剔除，返回可见实例数。
     *
     * @return 可见数量；{@code -1} 表示剔除未启用
     */
    public static int cullForParticleType(
            SimpleParticleType particleType,
            int activeSlots,
            Matrix4f projection,
            Matrix4f modelView) {
        if (!isRuntimeEnabled() || activeSlots <= 0) {
            return -1;
        }

        VicGpuParticleSsbo ssbo = VicGpuParticleSimPool.ssbo();
        ssbo.resetVisibleCounter();
        ssbo.clearDrawIndices(activeSlots);

        float[] planes = VicGpuFrustum.planesFromMatrices(projection, modelView);
        int typeFilter = particleType.toString().hashCode();

        cullProgram.bind();
        ssbo.bindForCull();
        cullProgram.setActiveCount(activeSlots);
        cullProgram.setParticleTypeFilter(typeFilter);
        cullProgram.setFrustumPlanes(planes);

        int groups = (activeSlots + 63) / 64;
        GL43.glDispatchCompute(groups, 1, 1);
        GL43.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT | GL43.GL_ATOMIC_COUNTER_BARRIER_BIT);

        cullProgram.unbind();
        ssbo.unbindAll();

        int visible = ssbo.readVisibleCount();
        int scanned = activeSlots;
        int culled = Math.max(0, scanned - visible);
        VicGpuPerformanceMonitor.recordCull(scanned, visible, culled);

        if (VicGpuComputeConfig.enableIndirectDraw()) {
            ssbo.writeIndirectInstanceCount(visible);
            VicGpuPerformanceMonitor.recordIndirectDraw(visible);
        }

        return visible;
    }
}
