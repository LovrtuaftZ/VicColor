// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;

public class ChromaBlockRenderer implements BlockEntityRenderer<ChromaBlockEntity> {

    public ChromaBlockRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            ChromaBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        ChromaColorSelection color = blockEntity.getColorSelection();
        float r = color.getRedFloat();
        float g = color.getGreenFloat();
        float b = color.getBlueFloat();

        poseStack.pushPose();
        VertexConsumer consumer = bufferSource.getBuffer(ChromaRenderTypes.SOLID_COLOR);
        Matrix4f matrix = poseStack.last().pose();

        drawFace(consumer, matrix, Direction.DOWN, r, g, b);
        drawFace(consumer, matrix, Direction.UP, r, g, b);
        drawFace(consumer, matrix, Direction.NORTH, r, g, b);
        drawFace(consumer, matrix, Direction.SOUTH, r, g, b);
        drawFace(consumer, matrix, Direction.WEST, r, g, b);
        drawFace(consumer, matrix, Direction.EAST, r, g, b);

        poseStack.popPose();
    }

    private static void drawFace(
            VertexConsumer consumer, Matrix4f matrix, Direction face, float r, float g, float b) {
        // Winding: counter-clockwise when viewed from outside (outward normal = face.getNormal()).
        switch (face) {
            case DOWN ->
                    quad(
                            consumer,
                            matrix,
                            0.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            0.0F,
                            1.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            r,
                            g,
                            b);
            case UP ->
                    quad(
                            consumer,
                            matrix,
                            0.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            0.0F,
                            r,
                            g,
                            b);
            case NORTH ->
                    quad(
                            consumer,
                            matrix,
                            1.0F,
                            0.0F,
                            0.0F,
                            0.0F,
                            0.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            0.0F,
                            1.0F,
                            1.0F,
                            0.0F,
                            r,
                            g,
                            b);
            case SOUTH ->
                    quad(
                            consumer,
                            matrix,
                            0.0F,
                            0.0F,
                            1.0F,
                            1.0F,
                            0.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            0.0F,
                            1.0F,
                            1.0F,
                            r,
                            g,
                            b);
            case WEST ->
                    quad(
                            consumer,
                            matrix,
                            0.0F,
                            0.0F,
                            1.0F,
                            0.0F,
                            0.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            1.0F,
                            r,
                            g,
                            b);
            case EAST ->
                    quad(
                            consumer,
                            matrix,
                            1.0F,
                            0.0F,
                            0.0F,
                            1.0F,
                            1.0F,
                            0.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            1.0F,
                            0.0F,
                            1.0F,
                            r,
                            g,
                            b);
        }
    }

    private static void quad(
            VertexConsumer consumer,
            Matrix4f matrix,
            float x1,
            float y1,
            float z1,
            float x2,
            float y2,
            float z2,
            float x3,
            float y3,
            float z3,
            float x4,
            float y4,
            float z4,
            float r,
            float g,
            float b) {
        consumer.vertex(matrix, x1, y1, z1).color(r, g, b, 1.0F).endVertex();
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, 1.0F).endVertex();
        consumer.vertex(matrix, x3, y3, z3).color(r, g, b, 1.0F).endVertex();
        consumer.vertex(matrix, x4, y4, z4).color(r, g, b, 1.0F).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(ChromaBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
