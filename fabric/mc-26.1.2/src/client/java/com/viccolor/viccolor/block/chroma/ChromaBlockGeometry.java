// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;



import com.mojang.blaze3d.vertex.PoseStack;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.core.Direction;

import net.minecraft.util.LightCoordsUtil;



final class ChromaBlockGeometry {



    private ChromaBlockGeometry() {}



    static void drawCube(

            VertexConsumer consumer,

            PoseStack.Pose pose,

            float r,

            float g,

            float b,

            boolean fullVertexFormat) {

        drawFace(consumer, pose, Direction.DOWN, r, g, b, fullVertexFormat);

        drawFace(consumer, pose, Direction.UP, r, g, b, fullVertexFormat);

        drawFace(consumer, pose, Direction.NORTH, r, g, b, fullVertexFormat);

        drawFace(consumer, pose, Direction.SOUTH, r, g, b, fullVertexFormat);

        drawFace(consumer, pose, Direction.WEST, r, g, b, fullVertexFormat);

        drawFace(consumer, pose, Direction.EAST, r, g, b, fullVertexFormat);

    }



    private static void drawFace(

            VertexConsumer consumer,

            PoseStack.Pose pose,

            Direction face,

            float r,

            float g,

            float b,

            boolean fullVertexFormat) {

        switch (face) {

            case DOWN ->

                    quad(

                            consumer,

                            pose,

                            face,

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

                            b,

                            fullVertexFormat);

            case UP ->

                    quad(

                            consumer,

                            pose,

                            face,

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

                            b,

                            fullVertexFormat);

            case NORTH ->

                    quad(

                            consumer,

                            pose,

                            face,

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

                            b,

                            fullVertexFormat);

            case SOUTH ->

                    quad(

                            consumer,

                            pose,

                            face,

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

                            b,

                            fullVertexFormat);

            case WEST ->

                    quad(

                            consumer,

                            pose,

                            face,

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

                            b,

                            fullVertexFormat);

            case EAST ->

                    quad(

                            consumer,

                            pose,

                            face,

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

                            b,

                            fullVertexFormat);

        }

    }



    private static void quad(

            VertexConsumer consumer,

            PoseStack.Pose pose,

            Direction face,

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

            float b,

            boolean fullVertexFormat) {

        addVertex(consumer, pose, face, x1, y1, z1, r, g, b, fullVertexFormat);

        addVertex(consumer, pose, face, x2, y2, z2, r, g, b, fullVertexFormat);

        addVertex(consumer, pose, face, x3, y3, z3, r, g, b, fullVertexFormat);

        addVertex(consumer, pose, face, x4, y4, z4, r, g, b, fullVertexFormat);

    }



    private static void addVertex(

            VertexConsumer consumer,

            PoseStack.Pose pose,

            Direction face,

            float x,

            float y,

            float z,

            float r,

            float g,

            float b,

            boolean fullVertexFormat) {

        var vertex = consumer.addVertex(pose, x, y, z).setColor(r, g, b, 1.0F);

        if (fullVertexFormat) {

            vertex.setUv(0.0F, 0.0F)

                    .setLight(LightCoordsUtil.FULL_BRIGHT)

                    .setNormal(pose, face.getStepX(), face.getStepY(), face.getStepZ());

        }

    }

}

