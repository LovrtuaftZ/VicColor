package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleAsyncTick;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleCpuConfig;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleGlobalTickScheduler;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleLifecycleBuckets;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputePipeline;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSimPool;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuTickExecutor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * 管理所有 VicColor 单粒子与粒子组。模拟在 CPU 多线程执行，渲染走 GPU 批量路径（{@link
 * com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleRenderer}），不再创建原版 Particle 对象。
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = com.viccolor.viccolor.VicColorMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VicParticleManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final VicParticleLifecycleBuckets<SingleParticle> singleBuckets =
            new VicParticleLifecycleBuckets<>();
    private static final List<ShapeParticleGroup> groups = new ArrayList<>();
    private static final List<TextParticleGroup> textGroups = new ArrayList<>();
    private static final List<ModelParticleGroup> modelGroups = new ArrayList<>();

    private static final int MAX_SINGLES = 65536;
    /** GPU 路径 shape/text 粒子总数上限。 */
    private static final int MAX_SHAPE_PARTICLES = 2_000_000;
    private static final int MAX_ACTIVE_GROUPS = 256;

    private static long worldTick;
    private static final Object TICK_LOCK = new Object();
    private static boolean cpuConfigLoaded;
    /** 本客户端 tick 是否已在 END 执行过 GPU compute（之后的 spawn 改走 CPU，避免错过当帧模拟）。 */
    private static boolean gpuComputeDoneThisClientTick;
    private static final ArrayList<VicParticleNetworkMessages.VicParticleSingleSpawnMessage> pendingSingles =
            new ArrayList<>();

    private VicParticleManager() {}

    public static long worldTick() {
        return worldTick;
    }

    public static List<SingleParticle> singlesView() {
        return Collections.unmodifiableList(singleBuckets.activeView());
    }

    public static List<ShapeParticleGroup> groupsView() {
        return Collections.unmodifiableList(groups);
    }

    public static List<TextParticleGroup> textGroupsView() {
        return Collections.unmodifiableList(textGroups);
    }

    public static List<ModelParticleGroup> modelGroupsView() {
        return Collections.unmodifiableList(modelGroups);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (event.phase == TickEvent.Phase.START
                    && (!singleBuckets.activeView().isEmpty()
                            || !groups.isEmpty()
                            || !textGroups.isEmpty()
                            || !modelGroups.isEmpty())) {
                clearAll();
            }
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            if (!cpuConfigLoaded) {
                VicParticleCpuConfig.loadFromDisk();
                cpuConfigLoaded = true;
            }
            gpuComputeDoneThisClientTick = false;
            worldTick++;
            VicParticleAsyncTick.submit(VicParticleManager::runParallelTick);
        } else if (event.phase == TickEvent.Phase.END) {
            VicParticleAsyncTick.awaitFrame();
            synchronized (TICK_LOCK) {
                flushPendingSinglesLocked();
                VicGpuComputePipeline.tickEndAndSync(singleBuckets);
                gpuComputeDoneThisClientTick = true;
            }
        }
    }

    private static void runParallelTick() {
        synchronized (TICK_LOCK) {
            runParallelTickLocked();
        }
    }

    private static void runParallelTickLocked() {
        VicParticleGlobalTickScheduler.tickSinglesAndGroups(
                singleBuckets, VicParticleObjectPools::releaseSingle, groups, textGroups, modelGroups);
    }

    public static void clearAll() {
        com.mojang.blaze3d.systems.RenderSystem.assertOnRenderThread();
        VicParticleAsyncTick.cancelAndAwait();
        synchronized (TICK_LOCK) {
            clearAllLocked();
        }
    }

    private static void clearAllLocked() {
        pendingSingles.clear();
        gpuComputeDoneThisClientTick = false;
        singleBuckets.clear(VicParticleObjectPools::releaseSingle);
        for (ShapeParticleGroup g : groups) {
            g.dispose();
        }
        groups.clear();
        for (TextParticleGroup g : textGroups) {
            g.dispose();
        }
        textGroups.clear();
        for (ModelParticleGroup g : modelGroups) {
            g.dispose();
        }
        modelGroups.clear();
        VicParticleFormulaCache.clear();
        VicParticleObjectPools.clearAllPools();
        VicParticleTickContextClear.clear();
        VicGpuParticleSpriteRegistry.invalidate();
        VicGpuParticleSimPool.clearAll();
        worldTick = 0L;
    }

    @SubscribeEvent
    public static void onClientStopping(net.minecraftforge.event.GameShuttingDownEvent event) {
        VicParticleAsyncTick.shutdown();
        VicGpuComputePipeline.clear();
        VicGpuTickExecutor.shutdown();
    }

    private static int countShapeParticles() {
        int count = 0;
        for (ShapeParticleGroup group : groups) {
            count += group.liveParticleCount();
        }
        for (TextParticleGroup group : textGroups) {
            count += group.liveParticleCount();
        }
        for (ModelParticleGroup group : modelGroups) {
            count += group.liveParticleCount();
        }
        return count;
    }

    private static void disposeOldestGroup() {
        if (!groups.isEmpty()) {
            ShapeParticleGroup oldest = groups.remove(0);
            oldest.dispose();
            return;
        }
        if (!textGroups.isEmpty()) {
            TextParticleGroup oldest = textGroups.remove(0);
            oldest.dispose();
            return;
        }
        if (!modelGroups.isEmpty()) {
            ModelParticleGroup oldest = modelGroups.remove(0);
            oldest.dispose();
        }
    }

    private static boolean ensureShapeSpawnCapacity(int sampleRate) {
        while (groups.size() + textGroups.size() + modelGroups.size() >= MAX_ACTIVE_GROUPS) {
            disposeOldestGroup();
        }
        while (countShapeParticles() + sampleRate > MAX_SHAPE_PARTICLES
                && (!groups.isEmpty() || !textGroups.isEmpty() || !modelGroups.isEmpty())) {
            disposeOldestGroup();
        }
        if (countShapeParticles() + sampleRate > MAX_SHAPE_PARTICLES) {
            LOGGER.warn(
                    "VicColor GPU shape: particle cap {} exceeded (need {})",
                    MAX_SHAPE_PARTICLES,
                    sampleRate);
            return false;
        }
        return true;
    }

    private static void ensureSingleSpawnCapacity() {
        ArrayList<SingleParticle> active = singleBuckets.activeView();
        while (active.size() >= MAX_SINGLES) {
            VicParticleObjectPools.releaseSingle(active.remove(0));
        }
    }

    private static final double[] ORIGIN_PIVOT = {0d, 0d, 0d};

    /**
     * 本 tick 的 GPU compute 是否已在 {@link TickEvent.ClientTickEvent} END 执行完毕。
     * 之后的 single 不再分配 GPU 槽位，改由 CPU tick 保证循环命令块每 tick 稳定生成。
     */
    public static boolean isPastGpuComputeThisClientTick() {
        return gpuComputeDoneThisClientTick;
    }

    /** 渲染前冲刷迟到的网络 spawn，并上传 SSBO（供 instanced 绘制）。 */
    public static void prepareClientRender() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            flushPendingSinglesLocked();
            VicGpuParticleSimPool.flushCpuBufferToGpuForDraw();
        }
    }

    /**
     * 网络包入队，在 ClientTick END（compute 前）或渲染前批量生成，避免：
     * <ul>
     *   <li>异步 shape tick 长时间占用 {@link #TICK_LOCK} 导致命令块 spawn 被阻塞丢失
     *   <li>spawn 落在 END compute 之后，GPU 槽位仍为死亡状态
     * </ul>
     */
    public static void spawnSingle(VicParticleNetworkMessages.VicParticleSingleSpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            pendingSingles.add(msg);
        }
    }

    private static void flushPendingSinglesLocked() {
        int count = pendingSingles.size();
        if (count == 0) {
            return;
        }
        for (int i = 0; i < count; i++) {
            spawnSingleLocked(pendingSingles.get(i));
        }
        pendingSingles.clear();
    }

    private static void spawnSingleLocked(VicParticleNetworkMessages.VicParticleSingleSpawnMessage msg) {
        ensureSingleSpawnCapacity();

        VicParticleCompiledFormula ex = VicParticleFormulaCache.motion(msg.exprCurrentX());
        VicParticleCompiledFormula ey = VicParticleFormulaCache.motion(msg.exprCurrentY());
        VicParticleCompiledFormula ez = VicParticleFormulaCache.motion(msg.exprCurrentZ());
        VicParticleCompiledFormula cr = VicParticleFormulaCache.color(msg.exprColorR());
        VicParticleCompiledFormula cg = VicParticleFormulaCache.color(msg.exprColorG());
        VicParticleCompiledFormula cb = VicParticleFormulaCache.color(msg.exprColorB());
        VicParticleCompiledFormula ca = VicParticleFormulaCache.color(msg.exprColorA());
        VicParticleCompiledFormula ps = VicParticleFormulaCache.color(msg.exprParticleScale());
        if (ex.isDefaultChannel() && ey.isDefaultChannel() && ez.isDefaultChannel()) {
            LOGGER.warn("VicColor single: all motion expressions empty or invalid");
        }

        SingleParticle sp = VicParticleObjectPools.obtainSingle();
        sp.init(
                msg.particleType(),
                msg.originX(),
                msg.originY(),
                msg.originZ(),
                msg.startX(),
                msg.startY(),
                msg.startZ(),
                msg.maxAge(),
                msg.speedScale(),
                msg.orbitSpec(),
                ex,
                ey,
                ez,
                cr,
                cg,
                cb,
                ca,
                ps);
        singleBuckets.add(sp);
    }

    public static void spawnShape(VicParticleNetworkMessages.VicParticleShapeSpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            spawnShapeLocked(msg);
        }
    }

    private static void spawnShapeLocked(VicParticleNetworkMessages.VicParticleShapeSpawnMessage msg) {
        if (msg.sampleRate() < 1) {
            LOGGER.warn("VicColor shape: sampleRate < 1");
            return;
        }
        if (!ensureShapeSpawnCapacity(msg.sampleRate())) {
            return;
        }

        double sampleStep = (msg.sampleEnd() - msg.sampleStart()) / msg.sampleRate();
        VicParticleCompiledFormula sx = VicParticleFormulaCache.motion(msg.exprShapeX());
        VicParticleCompiledFormula sy = VicParticleFormulaCache.motion(msg.exprShapeY());
        VicParticleCompiledFormula sz = VicParticleFormulaCache.motion(msg.exprShapeZ());
        VicParticleCompiledFormula ssr = VicParticleFormulaCache.color(msg.exprSpatialR());
        VicParticleCompiledFormula ssg = VicParticleFormulaCache.color(msg.exprSpatialG());
        VicParticleCompiledFormula ssb = VicParticleFormulaCache.color(msg.exprSpatialB());
        VicParticleCompiledFormula ssa = VicParticleFormulaCache.color(msg.exprSpatialA());
        VicParticleCompiledFormula gr = VicParticleFormulaCache.color(msg.exprGlobalR());
        VicParticleCompiledFormula gg = VicParticleFormulaCache.color(msg.exprGlobalG());
        VicParticleCompiledFormula gb = VicParticleFormulaCache.color(msg.exprGlobalB());
        VicParticleCompiledFormula ga = VicParticleFormulaCache.color(msg.exprGlobalA());
        VicParticleCompiledFormula ssc = VicParticleFormulaCache.color(msg.exprSpatialScale());
        VicParticleCompiledFormula gsc = VicParticleFormulaCache.color(msg.exprGlobalScale());
        VicParticleCompiledFormula wox = VicParticleFormulaCache.motion(msg.exprWholeOffsetX());
        VicParticleCompiledFormula woy = VicParticleFormulaCache.motion(msg.exprWholeOffsetY());
        VicParticleCompiledFormula woz = VicParticleFormulaCache.motion(msg.exprWholeOffsetZ());
        VicParticleCompiledFormula srx = VicParticleFormulaCache.motion(msg.exprSelfRotX());
        VicParticleCompiledFormula sry = VicParticleFormulaCache.motion(msg.exprSelfRotY());
        VicParticleCompiledFormula srz = VicParticleFormulaCache.motion(msg.exprSelfRotZ());

        VicParticleGroupTransform transform =
                msg.transformSpec().resolve(ORIGIN_PIVOT, ORIGIN_PIVOT);

        ArrayList<ShapeParticle> list = VicParticleObjectPools.obtainShapeGroupList(msg.sampleRate());
        VicParticleBindings scratch = new VicParticleBindings();
        scratch.originX = msg.originX();
        scratch.originY = msg.originY();
        scratch.originZ = msg.originZ();
        scratch.maxAge = msg.maxAge();
        scratch.speedScale = msg.speedScale();
        scratch.sampleRate = msg.sampleRate();
        scratch.sampleStart = msg.sampleStart();
        scratch.sampleEnd = msg.sampleEnd();
        scratch.sampleStep = sampleStep;
        transform.bindTo(scratch);
        scratch.particleType = msg.particleType().toString().hashCode();
        scratch.worldTick = worldTick;

        double[] pos = new double[3];
        for (int i = 0; i < msg.sampleRate(); i++) {
            scratch.sampleIndex = i;
            double t_sample = msg.sampleStart() + i * sampleStep;
            scratch.t_sample = t_sample;

            scratch.shapeX = VicParticleExpressionUtil.evalOrZero(sx, scratch);
            scratch.shapeY = VicParticleExpressionUtil.evalOrZero(sy, scratch);
            scratch.shapeZ = VicParticleExpressionUtil.evalOrZero(sz, scratch);

            VicParticleTransform.computeFinalWorldPosition(
                    scratch.shapeX,
                    scratch.shapeY,
                    scratch.shapeZ,
                    transform,
                    scratch.originX,
                    scratch.originY,
                    scratch.originZ,
                    pos);

            double pathProgress =
                    VicParticleShapeDraw.pathProgressFromTSample(
                            t_sample, msg.sampleStart(), msg.sampleEnd());
            ShapeParticle sp =
                    VicParticleObjectPools.obtainShape(
                            msg.particleType(), i, t_sample, pathProgress);
            sp.instance.setWorldPosition(pos[0], pos[1], pos[2]);
            if (msg.drawDuration() > 0) {
                sp.instance.hide();
            }
            list.add(sp);
        }

        ShapeParticleGroup group =
                new ShapeParticleGroup(
                        msg.particleType(),
                        list,
                        msg.originX(),
                        msg.originY(),
                        msg.originZ(),
                        msg.maxAge(),
                        msg.speedScale(),
                        msg.sampleStart(),
                        msg.sampleEnd(),
                        msg.sampleRate(),
                        transform,
                        sx,
                        sy,
                        sz,
                        ssr,
                        ssg,
                        ssb,
                        ssa,
                        gr,
                        gg,
                        gb,
                        ga,
                        ssc,
                        gsc,
                        wox,
                        woy,
                        woz,
                        srx,
                        sry,
                        srz,
                        msg.drawDuration());
        groups.add(group);
    }

    public static void spawnText(VicParticleNetworkMessages.VicParticleTextSpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            spawnTextLocked(msg);
        }
    }

    private static void spawnTextLocked(VicParticleNetworkMessages.VicParticleTextSpawnMessage msg) {
        if (msg.textContent() == null || msg.textContent().isEmpty()) {
            LOGGER.warn("VicColor text: empty textContent");
            return;
        }

        List<VicParticleTextSample> samples =
                VicParticleTextRasterizer.rasterize(
                        msg.textContent(),
                        msg.fontId(),
                        msg.glyphScale(),
                        msg.pixelStep(),
                        msg.charSpacing(),
                        msg.lineSpacing());
        if (samples.isEmpty()) {
            return;
        }
        if (!ensureShapeSpawnCapacity(samples.size())) {
            return;
        }

        VicParticleCompiledFormula ssr = VicParticleFormulaCache.color(msg.exprSpatialR());
        VicParticleCompiledFormula ssg = VicParticleFormulaCache.color(msg.exprSpatialG());
        VicParticleCompiledFormula ssb = VicParticleFormulaCache.color(msg.exprSpatialB());
        VicParticleCompiledFormula ssa = VicParticleFormulaCache.color(msg.exprSpatialA());
        VicParticleCompiledFormula gr = VicParticleFormulaCache.color(msg.exprGlobalR());
        VicParticleCompiledFormula gg = VicParticleFormulaCache.color(msg.exprGlobalG());
        VicParticleCompiledFormula gb = VicParticleFormulaCache.color(msg.exprGlobalB());
        VicParticleCompiledFormula ga = VicParticleFormulaCache.color(msg.exprGlobalA());
        VicParticleCompiledFormula ssc = VicParticleFormulaCache.color(msg.exprSpatialScale());
        VicParticleCompiledFormula gsc = VicParticleFormulaCache.color(msg.exprGlobalScale());
        VicParticleCompiledFormula wox = VicParticleFormulaCache.motion(msg.exprWholeOffsetX());
        VicParticleCompiledFormula woy = VicParticleFormulaCache.motion(msg.exprWholeOffsetY());
        VicParticleCompiledFormula woz = VicParticleFormulaCache.motion(msg.exprWholeOffsetZ());
        VicParticleCompiledFormula srx = VicParticleFormulaCache.motion(msg.exprSelfRotX());
        VicParticleCompiledFormula sry = VicParticleFormulaCache.motion(msg.exprSelfRotY());
        VicParticleCompiledFormula srz = VicParticleFormulaCache.motion(msg.exprSelfRotZ());

        VicParticleGroupTransform transform =
                msg.transformSpec()
                        .resolve(
                                VicParticlePivotUtil.geometricCenterFromTextSamples(samples),
                                ORIGIN_PIVOT);

        ArrayList<TextParticle> list = VicParticleObjectPools.obtainTextGroupList(samples.size());
        VicParticleBindings scratch = new VicParticleBindings();
        scratch.originX = msg.originX();
        scratch.originY = msg.originY();
        scratch.originZ = msg.originZ();
        scratch.maxAge = msg.maxAge();
        scratch.speedScale = msg.speedScale();
        scratch.sampleRate = samples.size();
        transform.bindTo(scratch);
        scratch.particleType = msg.particleType().toString().hashCode();
        scratch.worldTick = worldTick;

        double[] pos = new double[3];
        for (VicParticleTextSample sample : samples) {
            VicParticleTransform.computeFinalWorldPosition(
                    sample.localX(),
                    sample.localY(),
                    sample.localZ(),
                    transform,
                    scratch.originX,
                    scratch.originY,
                    scratch.originZ,
                    pos);

            TextParticle tp =
                    VicParticleObjectPools.obtainText(
                            msg.particleType(),
                            sample.localX(),
                            sample.localY(),
                            sample.localZ(),
                            sample.sampleIndex(),
                            sample.tSample(),
                            sample.pathProgress());
            tp.instance.setWorldPosition(pos[0], pos[1], pos[2]);
            if (msg.drawDuration() > 0) {
                tp.instance.hide();
            }
            list.add(tp);
        }

        if (list.isEmpty()) {
            VicParticleObjectPools.releaseTextGroupList(list);
            return;
        }

        TextParticleGroup group =
                new TextParticleGroup(
                        msg.particleType(),
                        list,
                        msg.originX(),
                        msg.originY(),
                        msg.originZ(),
                        msg.maxAge(),
                        msg.speedScale(),
                        list.size(),
                        transform,
                        ssr,
                        ssg,
                        ssb,
                        ssa,
                        gr,
                        gg,
                        gb,
                        ga,
                        ssc,
                        gsc,
                        wox,
                        woy,
                        woz,
                        srx,
                        sry,
                        srz,
                        msg.drawDuration());
        textGroups.add(group);
    }

    public static void spawnPointcloud(VicParticlePointDisplaySpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            spawnPointDisplayLocked(msg, true);
        }
    }

    public static void spawnModel(VicParticlePointDisplaySpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            spawnPointDisplayLocked(msg, false);
        }
    }

    public static void spawnImage(VicParticlePointDisplaySpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            spawnImageDisplayLocked(msg);
        }
    }

    private static void spawnImageDisplayLocked(VicParticlePointDisplaySpawnMessage msg) {
        List<VicParticleModelSample> samples =
                VicParticleImageLoader.load(
                        msg.dataFile(),
                        msg.modelScale(),
                        msg.pointStep(),
                        msg.maxPoints(),
                        msg.alphaThreshold(),
                        msg.rowSpacing(),
                        msg.colSpacing());
        spawnPointDisplayFromSamples(msg, samples);
    }

    private static void spawnPointDisplayLocked(VicParticlePointDisplaySpawnMessage msg, boolean pointcloud) {
        List<VicParticleModelSample> samples =
                pointcloud
                        ? VicParticlePointcloudLoader.load(
                                msg.dataFile(), msg.modelScale(), msg.pointStep(), msg.maxPoints())
                        : VicParticleMeshModelLoader.load(
                                msg.dataFile(), msg.modelScale(), msg.pointStep(), msg.maxPoints());
        spawnPointDisplayFromSamples(msg, samples);
    }

    private static void spawnPointDisplayFromSamples(
            VicParticlePointDisplaySpawnMessage msg, List<VicParticleModelSample> samples) {
        if (samples.isEmpty()) {
            return;
        }
        if (!ensureShapeSpawnCapacity(samples.size())) {
            return;
        }

        VicParticleCompiledFormula ssc = VicParticleFormulaCache.color(msg.exprSpatialScale());
        VicParticleCompiledFormula gsc = VicParticleFormulaCache.color(msg.exprGlobalScale());
        VicParticleCompiledFormula wox = VicParticleFormulaCache.motion(msg.exprWholeOffsetX());
        VicParticleCompiledFormula woy = VicParticleFormulaCache.motion(msg.exprWholeOffsetY());
        VicParticleCompiledFormula woz = VicParticleFormulaCache.motion(msg.exprWholeOffsetZ());
        VicParticleCompiledFormula srx = VicParticleFormulaCache.motion(msg.exprSelfRotX());
        VicParticleCompiledFormula sry = VicParticleFormulaCache.motion(msg.exprSelfRotY());
        VicParticleCompiledFormula srz = VicParticleFormulaCache.motion(msg.exprSelfRotZ());

        VicParticleGroupTransform transform =
                msg.transformSpec()
                        .resolve(
                                VicParticlePivotUtil.geometricCenter(samples),
                                ORIGIN_PIVOT);

        ArrayList<ModelParticle> list = VicParticleObjectPools.obtainModelGroupList(samples.size());
        VicParticleBindings scratch = new VicParticleBindings();
        scratch.originX = msg.originX();
        scratch.originY = msg.originY();
        scratch.originZ = msg.originZ();
        scratch.maxAge = msg.maxAge();
        scratch.speedScale = msg.speedScale();
        scratch.sampleRate = samples.size();
        transform.bindTo(scratch);
        scratch.particleType = msg.particleType().toString().hashCode();
        scratch.worldTick = worldTick;

        double[] pos = new double[3];
        for (VicParticleModelSample sample : samples) {
            VicParticleTransform.computeFinalWorldPosition(
                    sample.localX(),
                    sample.localY(),
                    sample.localZ(),
                    transform,
                    scratch.originX,
                    scratch.originY,
                    scratch.originZ,
                    pos);

            ModelParticle mp =
                    VicParticleObjectPools.obtainModel(
                            msg.particleType(),
                            sample.localX(),
                            sample.localY(),
                            sample.localZ(),
                            sample.sampleIndex(),
                            sample.sampleIndex(),
                            sample.pathProgress(),
                            sample.vertexR(),
                            sample.vertexG(),
                            sample.vertexB(),
                            sample.vertexA());
            mp.instance.setWorldPosition(pos[0], pos[1], pos[2]);
            if (msg.drawDuration() > 0) {
                mp.instance.hide();
            }
            list.add(mp);
        }

        if (list.isEmpty()) {
            VicParticleObjectPools.releaseModelGroupList(list);
            return;
        }

        ModelParticleGroup group =
                new ModelParticleGroup(
                        msg.particleType(),
                        list,
                        msg.originX(),
                        msg.originY(),
                        msg.originZ(),
                        msg.maxAge(),
                        msg.speedScale(),
                        list.size(),
                        transform,
                        ssc,
                        gsc,
                        wox,
                        woy,
                        woz,
                        srx,
                        sry,
                        srz,
                        msg.drawDuration(),
                        msg.brightness());
        modelGroups.add(group);
    }

    /** 避免 vicparticle.cpu 包对 manager 的循环依赖。 */
    private static final class VicParticleTickContextClear {
        private VicParticleTickContextClear() {}

        static void clear() {
            com.viccolor.viccolor.vicparticle.cpu.VicParticleTickContext.clearThreadLocals();
        }
    }
}
