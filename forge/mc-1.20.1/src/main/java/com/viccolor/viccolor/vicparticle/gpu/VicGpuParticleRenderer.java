package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.viccolor.viccolor.vicparticle.ShapeParticleGroup;
import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.TextParticleGroup;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 每帧收集全部可见 GPU 实例，按粒子类型分桶后批量绘制。 */
@OnlyIn(Dist.CLIENT)
public final class VicGpuParticleRenderer {

    private static final VicGpuRenderBatch BATCH = new VicGpuRenderBatch();

    private VicGpuParticleRenderer() {}

    public static void render(PoseStack poseStack, Camera camera, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.particleEngine == null) {
            return;
        }

        VicParticleManager.prepareClientRender();

        BATCH.clear();

        List<SingleParticle> singles = VicParticleManager.singlesView();
        for (SingleParticle single : singles) {
            BATCH.add(single.instance());
        }

        for (ShapeParticleGroup group : VicParticleManager.groupsView()) {
            group.collectVisibleInstances(BATCH);
        }

        for (TextParticleGroup group : VicParticleManager.textGroupsView()) {
            group.collectVisibleInstances(BATCH);
        }

        for (com.viccolor.viccolor.vicparticle.ModelParticleGroup group :
                VicParticleManager.modelGroupsView()) {
            group.collectVisibleInstances(BATCH);
        }

        if (BATCH.instanceCount() == 0) {
            return;
        }

        LightTexture lightTexture = mc.gameRenderer.lightTexture();
        lightTexture.turnOnLightLayer();
        RenderSystem.enableDepthTest();

        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.mulPoseMatrix(poseStack.last().pose());
        RenderSystem.applyModelViewMatrix();

        try {
            BATCH.render(mc, camera, partialTick, mc.getTextureManager());
        } finally {
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            lightTexture.turnOffLightLayer();
        }
    }

    public static int lastRenderedCount() {
        return BATCH.instanceCount();
    }
}
