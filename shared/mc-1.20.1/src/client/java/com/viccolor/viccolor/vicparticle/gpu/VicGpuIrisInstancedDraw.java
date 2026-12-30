// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureManager;

/** Iris 实验性 instancing 的 GL 状态（ParticleEngine pass，对齐 Legacy renderType.begin）。 */
public final class VicGpuIrisInstancedDraw {

    /** RenderPass uniform：2=全部像素（Iris 单 pass，与 Legacy 粒子 pass 一致）。 */
    static final int PASS_ALL = 2;

    private VicGpuIrisInstancedDraw() {}

    /** Iris + enable_iris_instanced + ParticleEngine pass 内 raw GL instancing。 */
    static boolean useIrisInstancedPass(boolean inParticleEnginePass) {
        return inParticleEnginePass
                && VicGpuShaderPackCompat.isShaderPackInUse()
                && VicGpuComputeConfig.enableIrisInstanced();
    }

    /** Legacy BufferBuilder 粒子 pass（enable_iris_instanced=false 时）。 */
    static boolean useParticlePassPath(boolean inParticleEnginePass) {
        return inParticleEnginePass
                && VicGpuShaderPackCompat.isShaderPackInUse()
                && !VicGpuComputeConfig.enableIrisInstanced();
    }

    /** 复用 {@link ParticleRenderType#begin} 的 Iris 半透明 GL 状态，再绑定 raw GL 着色器绘制。 */
    static void beginIrisInstancedPass(ParticleRenderType renderType, TextureManager textureManager) {
        VicGpuIrisRenderBridge.beginParticlePass(renderType);
        renderType.begin(Tesselator.getInstance().getBuilder(), textureManager);
        Tesselator.getInstance().getBuilder().clear();
    }

    static void endIrisInstancedPass(ParticleRenderType renderType) {
        renderType.end(Tesselator.getInstance());
        Tesselator.getInstance().getBuilder().clear();
        VicGpuIrisRenderBridge.endParticlePass(renderType);
    }

    static void beginParticlePass(ParticleRenderType renderType, TextureManager textureManager) {
        renderType.begin(Tesselator.getInstance().getBuilder(), textureManager);
    }

    static void endParticlePass(ParticleRenderType renderType) {
        renderType.end(Tesselator.getInstance());
        Tesselator.getInstance().getBuilder().clear();
    }
}
