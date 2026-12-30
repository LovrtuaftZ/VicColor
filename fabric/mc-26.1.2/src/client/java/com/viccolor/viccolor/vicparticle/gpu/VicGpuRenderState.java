// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureManager;

/** 复用原版 {@link SingleQuadParticle.Layer} 的混合/深度/图集绑定，但不创建 BufferBuilder。 */
final class VicGpuRenderState {

    private VicGpuRenderState() {}

    static void begin(SingleQuadParticle.Layer layer, TextureManager textureManager) {
        if (layer == null) {
            return;
        }
        VicGpuGlCompat.bindAtlasTexture(textureManager, layer.textureAtlasLocation(), 0);
        if (layer.translucent()) {
            applyTranslucentState();
            return;
        }
        VicGpuGlCompat.disableBlend();
        VicGpuGlCompat.depthMask(true);
        VicGpuGlCompat.enableDepthTest();
    }

    /** Iris 半透明 FBO 需 depthMask(false) + 分离 Alpha 混合（与原版粒子 translucent 一致）。 */
    private static void applyTranslucentState() {
        VicGpuGlCompat.enableDepthTest();
        VicGpuGlCompat.depthMask(false);
        VicGpuGlCompat.disableCull();
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            VicGpuInstancedUniforms.applyIrisBlendFunc();
        } else {
            VicGpuGlCompat.enableBlend();
            VicGpuGlCompat.defaultBlendFunc();
        }
    }

    static void end(SingleQuadParticle.Layer layer) {
        if (layer == null) {
            return;
        }
        Tesselator.getInstance().clear();
    }
}
