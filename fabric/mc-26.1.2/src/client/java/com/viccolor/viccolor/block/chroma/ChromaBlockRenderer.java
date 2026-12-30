// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class ChromaBlockRenderer implements BlockEntityRenderer<ChromaBlockEntity, ChromaBlockRenderState> {

    public ChromaBlockRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public ChromaBlockRenderState createRenderState() {
        return new ChromaBlockRenderState();
    }

    @Override
    public void extractRenderState(
            ChromaBlockEntity blockEntity,
            ChromaBlockRenderState state,
            float partialTicks,
            Vec3 cameraPosition,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        ChromaColorSelection color = blockEntity.getColorSelection();
        state.red = color.getRedFloat();
        state.green = color.getGreenFloat();
        state.blue = color.getBlueFloat();
    }

    @Override
    public void submit(
            ChromaBlockRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (state.blockPos != null) {
            ChromaBlockRenderQueue.enqueue(state.blockPos, state.red, state.green, state.blue);
        }
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
