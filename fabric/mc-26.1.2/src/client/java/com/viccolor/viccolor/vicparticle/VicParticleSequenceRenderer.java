// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuRenderRouting;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * 在主世界 pass 末尾绘制序列视频面片（圆柱广告牌：Yaw 朝向镜头，保持直立）。
 */
public final class VicParticleSequenceRenderer {

    private VicParticleSequenceRenderer() {}

    public static void register() {
        LevelRenderEvents.END_MAIN.register(VicParticleSequenceRenderer::renderPlayers);
    }

    private static void renderPlayers(
            net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context) {
        List<VicParticleSequencePlayer> players = VicParticleSequenceManager.snapshotAlive();
        if (players.isEmpty()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        if (VicGpuRenderRouting.isShaderPackInUse()) {
            VicGpuRenderRouting.bindChromaGbufferFramebuffer();
        }

        Camera camera = context.gameRenderer().getMainCamera();
        double camX = camera.position().x;
        double camY = camera.position().y;
        double camZ = camera.position().z;
        float yawRad = yawTowardsCamera(camera);

        PoseStack poseStack = context.poseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();

        for (VicParticleSequencePlayer player : players) {
            if (player.isDead()) {
                continue;
            }
            Identifier textureId = player.textures().textureId();
            RenderType renderType = VicParticleSequenceRenderTypes.of(textureId);
            VertexConsumer consumer = bufferSource.getBuffer(renderType);

            float halfW = (float) (player.widthBlocks() * 0.5d);
            float halfH = (float) (player.heightBlocks() * 0.5d);

            poseStack.pushPose();
            poseStack.translate(
                    player.originX() - camX, player.originY() - camY, player.originZ() - camZ);
            // 仅绕 Y 朝向镜头，保持画面直立
            poseStack.mulPose(new Quaternionf().rotationY((float) Math.PI - yawRad));

            Matrix4f matrix = poseStack.last().pose();
            // 与静态 image 点云一致：竖直 XY 平面，面向 +Z 局部
            vertex(consumer, matrix, -halfW, -halfH, 0f, 0f, 1f);
            vertex(consumer, matrix, halfW, -halfH, 0f, 1f, 1f);
            vertex(consumer, matrix, halfW, halfH, 0f, 1f, 0f);
            vertex(consumer, matrix, -halfW, halfH, 0f, 0f, 0f);

            poseStack.popPose();
            bufferSource.endBatch(renderType);
        }
    }

    private static float yawTowardsCamera(Camera camera) {
        var forward = camera.forwardVector();
        return (float) Math.atan2(forward.x(), forward.z());
    }

    private static void vertex(
            VertexConsumer consumer,
            Matrix4f matrix,
            float x,
            float y,
            float z,
            float u,
            float v) {
        consumer.addVertex(matrix, x, y, z).setUv(u, v).setColor(255, 255, 255, 255);
    }
}
