// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

/**
 * VicColor 粒子绘制时机路由。
 *
 * <p>无光影：须在 {@link net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents#LAST}（云层与
 * {@code transparencyChain} 合成之后）绘制，否则 instanced 写入 {@code particlesTarget} 会被白云漂白遮挡。
 *
 * <p>Iris：须在 {@link com.viccolor.viccolor.mixin.ParticleEngineMixin} 粒子 pass（Legacy BufferBuilder /
 * Iris 粒子着色器合成）。raw GL instancing 在 Complementary 下暂不可用，见 {@link VicGpuInstancedShader}。
 */
public final class VicGpuRenderRouting {

    private VicGpuRenderRouting() {}

    /** 无光影 / 原版云：主路径为 renderLevel 末尾（LAST）。 */
    public static boolean usePostWorldCompositePass() {
        return !VicGpuShaderPackCompat.isShaderPackInUse();
    }

    /** Iris 光影：Legacy 主路径为 ParticleEngine 粒子 pass。 */
    public static boolean useParticleEnginePass() {
        return VicGpuShaderPackCompat.isShaderPackInUse();
    }

    /** Iris 下 raw GL instancing 是否实际参与绘制（P1 暂为 false，走 Legacy）。 */
    public static boolean useIrisInstancedPass() {
        return VicGpuInstancedShader.isIrisRawGlDrawEnabled();
    }
}
