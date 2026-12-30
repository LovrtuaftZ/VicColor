// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class DecorativeEndGatewayRenderer extends TheEndPortalRenderer<DecorativeEndGatewayBlockEntity> {

    private static final ResourceLocation BEAM_LOCATION =
            new ResourceLocation("textures/entity/end_gateway_beam.png");

    public DecorativeEndGatewayRenderer(
            net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            DecorativeEndGatewayBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        if (blockEntity.isSpawning() || blockEntity.isCoolingDown()) {
            float progress =
                    blockEntity.isSpawning()
                            ? blockEntity.getSpawnPercent(partialTick)
                            : blockEntity.getCooldownPercent(partialTick);
            double beamHeight =
                    blockEntity.isSpawning()
                            ? blockEntity.getLevel().getMaxBuildHeight()
                            : 50.0D;
            progress = Mth.sin(progress * (float) Math.PI);
            int beamLength = Mth.floor(progress * beamHeight);
            float[] color =
                    blockEntity.isSpawning()
                            ? DyeColor.MAGENTA.getTextureDiffuseColors()
                            : DyeColor.PURPLE.getTextureDiffuseColors();
            long gameTime = blockEntity.getLevel().getGameTime();
            BeaconRenderer.renderBeaconBeam(
                    poseStack,
                    bufferSource,
                    BEAM_LOCATION,
                    partialTick,
                    progress,
                    gameTime,
                    -beamLength,
                    beamLength * 2,
                    color,
                    0.15F,
                    0.175F);
        }

        super.render(blockEntity, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    protected float getOffsetUp() {
        return 1.0F;
    }

    @Override
    protected float getOffsetDown() {
        return 0.0F;
    }

    @Override
    protected RenderType renderType() {
        return RenderType.endGateway();
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
