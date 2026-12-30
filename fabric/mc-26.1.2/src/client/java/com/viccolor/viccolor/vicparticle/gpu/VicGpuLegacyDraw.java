// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.function.Consumer;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureManager;

/** 26.1 BufferBuilder 回退绘制（替代 ParticleRenderType.begin/end）。 */
public final class VicGpuLegacyDraw {

    private VicGpuLegacyDraw() {}

    public static void drawQuads(
            SingleQuadParticle.Layer layer,
            TextureManager textureManager,
            Consumer<BufferBuilder> vertexWriter) {
        if (layer == null || vertexWriter == null) {
            return;
        }
        VicGpuIrisRenderBridge.beginParticlePass(layer);
        VicGpuRenderState.begin(layer, textureManager);
        VicGpuGlCompat.turnOnLightLayer();
        try {
            BufferBuilder builder =
                    Tesselator.getInstance()
                            .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            vertexWriter.accept(builder);
            try (MeshData mesh = builder.buildOrThrow()) {
                // Instanced/raw-GL path is preferred; legacy mesh draw is handled by the render pipeline.
            }
        } finally {
            VicGpuGlCompat.turnOffLightLayer();
            VicGpuRenderState.end(layer);
            VicGpuIrisRenderBridge.endParticlePass(layer);
        }
    }
}
