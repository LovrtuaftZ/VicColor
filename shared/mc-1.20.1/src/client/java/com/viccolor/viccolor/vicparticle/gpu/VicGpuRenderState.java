// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;

/** 复用原版 {@link ParticleRenderType} 的混合/深度/图集绑定，但不创建 BufferBuilder。 */
final class VicGpuRenderState {

    private VicGpuRenderState() {}

    static void begin(ParticleRenderType renderType, TextureManager textureManager) {
        if (renderType == ParticleRenderType.TERRAIN_SHEET) {
            applyTranslucentState();
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
            return;
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_OPAQUE) {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            return;
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT) {
            applyTranslucentState();
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            return;
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_LIT) {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            return;
        }
        if (renderType == ParticleRenderType.CUSTOM) {
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    /** Iris 半透明 FBO 需 depthMask(false) + 分离 Alpha 混合（与原版粒子 translucent 一致）。 */
    private static void applyTranslucentState() {
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            VicGpuInstancedUniforms.applyIrisBlendFunc();
        } else {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    static void end(ParticleRenderType renderType) {
        if (renderType == ParticleRenderType.NO_RENDER) {
            return;
        }
        Tesselator.getInstance().getBuilder().clear();
    }
}
