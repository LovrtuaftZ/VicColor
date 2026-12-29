package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 复用原版 {@link ParticleRenderType} 的混合/深度/图集绑定，但不创建 BufferBuilder。 */
@OnlyIn(Dist.CLIENT)
final class VicGpuRenderState {

    private VicGpuRenderState() {}

    static void begin(ParticleRenderType renderType, TextureManager textureManager) {
        if (renderType == ParticleRenderType.TERRAIN_SHEET) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
            return;
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_OPAQUE) {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            return;
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT) {
            RenderSystem.depthMask(true);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return;
        }
        if (renderType == ParticleRenderType.PARTICLE_SHEET_LIT) {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            return;
        }
        if (renderType == ParticleRenderType.CUSTOM) {
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    static void end(ParticleRenderType renderType) {
        if (renderType == ParticleRenderType.NO_RENDER) {
            return;
        }
        Tesselator.getInstance().getBuilder().clear();
    }
}
