// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

/**
 * VicColor 粒子绘制时机路由。
 *
 * <p>MC 26.1 统一走 {@link net.minecraft.client.particle.ParticleEngine#extract} +
 * {@link net.minecraft.client.renderer.state.level.ParticlesRenderState#submit} 管线（与原版粒子同路径，
 * 无光影 / Iris 均可用）。
 */
public final class VicGpuRenderRouting {

    private VicGpuRenderRouting() {}

    /**
     * 26.1.2 的 ParticleEngineMixin 只向原版 QuadParticleRenderState 写入实时实例。
     * 旧的单精度快照和仅 SSBO 可见的模拟输出都不能供这个后端使用。
     */
    public static boolean usesQuadState() {
        return true;
    }

    /** 保留旧 API；MC 26.1 下不再使用 LevelRenderEvents 补绘 billboard。 */
    public static boolean usePostWorldCompositePass() {
        return false;
    }

    /** 保留旧 API；VicColor 粒子改由 extract 写入 ParticlesRenderState。 */
    public static boolean useParticleEnginePass() {
        return false;
    }

    /** Iris 下 raw GL instancing 是否实际参与绘制（P1 暂为 false，走 QuadParticleRenderState）。 */
    public static boolean useIrisInstancedPass() {
        return !usesQuadState() && VicGpuInstancedShader.isIrisRawGlDrawEnabled();
    }

    /** 是否启用 Iris / Oculus 光影包。 */
    public static boolean isShaderPackInUse() {
        return VicGpuShaderPackCompat.isShaderPackInUse();
    }

    /** Iris 下绑定 gbuffer，供色度块等不透明自定义几何写入光影管线。 */
    public static boolean bindChromaGbufferFramebuffer() {
        return VicGpuIrisFramebufferBridge.bindGbufferFramebuffer();
    }
}
