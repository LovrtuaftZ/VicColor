// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/** An upright, full-bright quad. Its size in blocks stays constant as the camera moves. */
public final class VicParticleSequenceRenderer {
    private VicParticleSequenceRenderer() {}

    public static void render(PoseStack pose, Camera camera) {
        var players = VicParticleSequenceManager.snapshotAlive();
        if (players.isEmpty()) return;
        var source = Minecraft.getInstance().renderBuffers().bufferSource();
        var eye = camera.getPosition();
        for (var player : players) {
            if (player.isDead()) continue;
            var type = RenderType.entityTranslucentEmissive(player.textures().textureId());
            var output = source.getBuffer(type);
            float w = (float) (player.widthBlocks() * .5);
            float h = (float) (player.heightBlocks() * .5);
            pose.pushPose();
            try {
                pose.translate(player.originX() - eye.x, player.originY() - eye.y, player.originZ() - eye.z);
                pose.mulPose(Axis.YP.rotationDegrees(180 - camera.getYRot()));
                var basis = pose.last().pose();
                vertex(output, basis, -w,-h, 0,1);
                vertex(output, basis,  w,-h, 1,1);
                vertex(output, basis,  w, h, 1,0);
                vertex(output, basis, -w, h, 0,0);
            } finally {
                pose.popPose();
            }
            source.endBatch(type);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, float x, float y, float u, float v) {
        out.vertex(pose, x, y, 0).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0, 0, 1).endVertex();
    }
}
