// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.scriptengine.ParticleRuntime;
import com.viccolor.viccolor.vicparticle.ModelParticleGroup;
import com.viccolor.viccolor.vicparticle.ShapeParticleGroup;
import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.TextParticleGroup;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuPerformanceMonitor.BillboardPath;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.slf4j.Logger;

/** 公式 / Simulated Script 粒子：按类型分桶 billboard 绘制（Refresh 见 VicRefreshPointRenderer）。 */
public final class VicGpuParticleRenderer {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final VicGpuRenderBatch BATCH = new VicGpuRenderBatch();
    private static final VicGpuRenderBatch QUAD_BATCH = new VicGpuRenderBatch(false);
    /** 模型/点云组单独绘制，避免 12k 点云与动画模型混桶后视锥剔除误杀后者。 */
    private static final VicGpuRenderBatch MODEL_GROUP_BATCH = new VicGpuRenderBatch(false);
    /** 文本组单独绘制：需实时 facing + 半透明排序，且勿与 legacy single 的 worker pack 混桶。 */
    private static final VicGpuRenderBatch TEXT_GROUP_BATCH = new VicGpuRenderBatch(false);
    /** 形状组单独绘制：orbit 等公式粒子勿与 legacy single 同桶 legacy 绘制。 */
    private static final VicGpuRenderBatch SHAPE_GROUP_BATCH = new VicGpuRenderBatch(false);

    private static int lastBillboardCount;
    private static boolean loggedDebugOnce;

    private VicGpuParticleRenderer() {}

    /** MC 26.1：写入 {@link QuadParticleRenderState}，由原版粒子管线提交。 */
    public static int extractBillboards(QuadParticleRenderState quadState, Camera camera, float partialTick) {
        if (quadState == null) {
            return 0;
        }
        if (!VicRenderFrameGuard.tryBeginBillboardPass()) {
            return 0;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.particleEngine == null) {
            return 0;
        }

        VicParticleManager.prepareClientRender();
        VicEffectLodGate.beginFrameDraw(camera);
        return extractLiveBillboards(quadState, mc, camera, partialTick);
    }

    /** 同一提取中按现有顺序逐组写入。批次只在本次调用中持有引用，对象池复用不会重播旧实例。 */
    static int extractLiveBillboards(
            QuadParticleRenderState quadState, Minecraft mc, Camera camera, float partialTick) {
        try {
            return submitLiveGroups(QUAD_BATCH, quadState, mc, camera, partialTick);
        } finally {
            QUAD_BATCH.clear();
        }
    }

    private static int submitLiveGroups(VicGpuRenderBatch batch, QuadParticleRenderState quadState,
            Minecraft mc, Camera camera, float partialTick) {
        int alive = 0;
        int submitted = 0;
        for (ModelParticleGroup group : VicParticleManager.modelGroupsView()) {
            alive += group.liveParticleCount();
            group.collectVisibleInstances(batch);
            submitted += batch.drainToQuadState(quadState, mc, camera, partialTick);
        }
        for (TextParticleGroup group : VicParticleManager.textGroupsView()) {
            alive += group.liveParticleCount();
            group.collectVisibleInstances(batch);
            submitted += batch.drainToQuadState(quadState, mc, camera, partialTick);
        }
        for (ShapeParticleGroup group : VicParticleManager.groupsView()) {
            alive += group.liveParticleCount();
            group.collectVisibleInstances(batch);
            submitted += batch.drainToQuadState(quadState, mc, camera, partialTick);
        }
        alive += collectSinglesAndScripts(batch);
        submitted += batch.drainToQuadState(quadState, mc, camera, partialTick);
        lastBillboardCount = submitted;
        VicGpuPerformanceMonitor.recordQuadFrame(alive, submitted);
        return lastBillboardCount;
    }

    public static void renderInParticlePass(PoseStack poseStack, Camera camera, float partialTick) {
        renderInternal(poseStack, camera, partialTick, false, true);
    }

    public static void render(PoseStack poseStack, Camera camera, float partialTick) {
        renderInternal(poseStack, camera, partialTick, true, false);
    }

    private static void renderInternal(
            PoseStack poseStack,
            Camera camera,
            float partialTick,
            boolean applyParticleModelView,
            boolean inParticleEnginePass) {
        if (!VicRenderFrameGuard.tryBeginBillboardPass()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.particleEngine == null) {
            return;
        }

        VicParticleManager.prepareClientRender();
        VicEffectLodGate.beginFrameDraw(camera);
        BATCH.clear();
        collectSinglesAndScripts(BATCH);
        if (BATCH.instanceCount() == 0
                && VicParticleManager.liveModelGroupCount() == 0
                && VicParticleManager.liveTextGroupCount() == 0
                && VicParticleManager.liveShapeGroupCount() == 0) {
            lastBillboardCount = 0;
            VicGpuPerformanceMonitor.recordBillboardFrame(BillboardPath.NONE, 0);
            return;
        }

        RenderTotals totals;
        if (applyParticleModelView) {
            VicGpuGlCompat.turnOnLightLayer();
            VicGpuGlCompat.enableDepthTest();
            VicGpuGlCompat.depthMask(true);
            try {
                totals =
                        renderBillboardBatches(
                                mc,
                                poseStack,
                                camera,
                                partialTick,
                                applyParticleModelView,
                                inParticleEnginePass);
            } finally {
                VicGpuGlCompat.turnOffLightLayer();
            }
        } else {
            totals =
                    renderBillboardBatches(
                            mc,
                            poseStack,
                            camera,
                            partialTick,
                            applyParticleModelView,
                            inParticleEnginePass);
        }

        lastBillboardCount =
                BATCH.instanceCount()
                        + totals.modelGroupInstances
                        + totals.textGroupInstances
                        + totals.shapeGroupInstances;
        if (lastBillboardCount == 0) {
            VicGpuPerformanceMonitor.recordBillboardFrame(BillboardPath.NONE, 0);
            return;
        }

        VicGpuPerformanceMonitor.recordBillboardFrame(totals.path, lastBillboardCount);

        if (VicGpuComputeConfig.debug() && !loggedDebugOnce) {
            loggedDebugOnce = true;
            LOGGER.info(
                    "VicColor billboard render: instances={} path={}",
                    lastBillboardCount,
                    totals.path.id());
        }
    }

    private static final class RenderTotals {
        private BillboardPath path = BillboardPath.NONE;
        private int modelGroupInstances;
        private int textGroupInstances;
        private int shapeGroupInstances;
    }

    private static RenderTotals renderBillboardBatches(
            Minecraft mc,
            PoseStack poseStack,
            Camera camera,
            float partialTick,
            boolean applyParticleModelView,
            boolean inParticleEnginePass) {
        RenderTotals totals = new RenderTotals();
        for (ModelParticleGroup group : VicParticleManager.modelGroupsView()) {
            MODEL_GROUP_BATCH.clear();
            group.collectVisibleInstances(MODEL_GROUP_BATCH);
            if (MODEL_GROUP_BATCH.instanceCount() <= 0) {
                continue;
            }
            MODEL_GROUP_BATCH.extractRenderState(
                    mc,
                    poseStack,
                    camera,
                    partialTick,
                    mc.getTextureManager(),
                    applyParticleModelView,
                    inParticleEnginePass);
            totals.modelGroupInstances += MODEL_GROUP_BATCH.instanceCount();
            totals.path = MODEL_GROUP_BATCH.lastBillboardPath();
        }
        for (TextParticleGroup group : VicParticleManager.textGroupsView()) {
            TEXT_GROUP_BATCH.clear();
            group.collectVisibleInstances(TEXT_GROUP_BATCH);
            if (TEXT_GROUP_BATCH.instanceCount() <= 0) {
                continue;
            }
            TEXT_GROUP_BATCH.extractRenderState(
                    mc,
                    poseStack,
                    camera,
                    partialTick,
                    mc.getTextureManager(),
                    applyParticleModelView,
                    inParticleEnginePass);
            totals.textGroupInstances += TEXT_GROUP_BATCH.instanceCount();
            totals.path = TEXT_GROUP_BATCH.lastBillboardPath();
        }
        for (ShapeParticleGroup group : VicParticleManager.groupsView()) {
            SHAPE_GROUP_BATCH.clear();
            group.collectVisibleInstances(SHAPE_GROUP_BATCH);
            if (SHAPE_GROUP_BATCH.instanceCount() <= 0) {
                continue;
            }
            SHAPE_GROUP_BATCH.extractRenderState(
                    mc,
                    poseStack,
                    camera,
                    partialTick,
                    mc.getTextureManager(),
                    applyParticleModelView,
                    inParticleEnginePass);
            totals.shapeGroupInstances += SHAPE_GROUP_BATCH.instanceCount();
            totals.path = SHAPE_GROUP_BATCH.lastBillboardPath();
        }
        if (BATCH.instanceCount() > 0) {
            BATCH.extractRenderState(
                    mc,
                    poseStack,
                    camera,
                    partialTick,
                    mc.getTextureManager(),
                    applyParticleModelView,
                    inParticleEnginePass);
            totals.path = BATCH.lastBillboardPath();
        }
        return totals;
    }

    private static int collectSinglesAndScripts(VicGpuRenderBatch batch) {
        int alive = 0;
        for (SingleParticle single : VicParticleManager.singlesView()) {
            VicGpuParticleInstance instance = single.instance();
            if (instance.isAlive()) {
                alive++;
                batch.add(instance);
            }
        }
        ParticleRuntime scripts = ParticleRuntime.getInstance();
        scripts.collectVisibleGpuInstances(batch::add);
        return alive + scripts.liveCount();
    }

    public static int lastRenderedCount() {
        return lastBillboardCount;
    }

    public static int lastBillboardCount() {
        return lastBillboardCount;
    }

    static void resetFrameStats() {
        lastBillboardCount = 0;
        VicGpuPerformanceMonitor.resetFrameStats();
    }

    static void onShaderPackToggled() {
        loggedDebugOnce = false;
        VicGpuParticleExtractBridge.onShaderPackToggled();
    }
}
