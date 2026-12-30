// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureManager;

/** Iris 实验性 instancing 的 GL 状态（ParticleEngine pass，对齐 Legacy layer begin）。 */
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

    static void beginIrisInstancedPass(
            SingleQuadParticle.Layer layer, TextureManager textureManager) {
        VicGpuIrisRenderBridge.beginParticlePass(layer);
        VicGpuRenderState.begin(layer, textureManager);
        Tesselator.getInstance().clear();
    }

    static void endIrisInstancedPass(SingleQuadParticle.Layer layer) {
        VicGpuRenderState.end(layer);
        Tesselator.getInstance().clear();
        VicGpuIrisRenderBridge.endParticlePass(layer);
    }

    static void beginParticlePass(
            SingleQuadParticle.Layer layer, TextureManager textureManager) {
        VicGpuRenderState.begin(layer, textureManager);
    }

    static void endParticlePass(SingleQuadParticle.Layer layer) {
        VicGpuRenderState.end(layer);
        Tesselator.getInstance().clear();
    }
}
