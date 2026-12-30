// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuRenderRouting;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * 在主世界 pass 末尾补绘色度块纯色立方体。
 *
 * <p>Iris 光影：须写入 gbuffer（{@link VicGpuIrisFramebufferBridge#bindGbufferFramebuffer()}），
 * 否则绘制结果不会进入 Complementary 合成管线。
 */
public final class ChromaBlockIrisWorldRenderer {

    private ChromaBlockIrisWorldRenderer() {}

    public static void register() {
        LevelRenderEvents.START_MAIN.register(context -> ChromaBlockRenderQueue.beginFrame());
        LevelRenderEvents.END_MAIN.register(ChromaBlockIrisWorldRenderer::renderQueuedCubes);
    }

    private static void renderQueuedCubes(
            net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context) {
        List<ChromaBlockRenderQueue.PendingCube> cubes = ChromaBlockRenderQueue.drain();
        if (cubes.isEmpty()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        boolean irisActive = VicGpuRenderRouting.isShaderPackInUse();
        if (irisActive) {
            ChromaBlockIrisPipelineCompat.register(ChromaRenderTypes.solidPipeline());
            VicGpuRenderRouting.bindChromaGbufferFramebuffer();
        }

        Camera camera = context.gameRenderer().getMainCamera();
        double camX = camera.position().x;
        double camY = camera.position().y;
        double camZ = camera.position().z;

        PoseStack poseStack = context.poseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(ChromaRenderTypes.solidColor());

        for (ChromaBlockRenderQueue.PendingCube cube : cubes) {
            poseStack.pushPose();
            poseStack.translate(cube.x() - camX, cube.y() - camY, cube.z() - camZ);
            ChromaBlockGeometry.drawCube(
                    consumer, poseStack.last(), cube.red(), cube.green(), cube.blue(), false);
            poseStack.popPose();
        }

        bufferSource.endBatch(ChromaRenderTypes.solidColor());
    }
}
