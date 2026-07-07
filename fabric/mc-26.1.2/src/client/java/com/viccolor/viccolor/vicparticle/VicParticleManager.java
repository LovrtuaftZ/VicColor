package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleAsyncTick;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleCpuConfig;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleGlobalTickScheduler;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleLifecycleBuckets;
import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputePipeline;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuMemoryManager;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSimPool;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuPerformanceMonitor;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuTickExecutor;
import com.viccolor.viccolor.vicparticle.gpu.VicParticleRenderPack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/**
 * 管理所有 VicColor 单粒子与粒子组。模拟在 CPU 多线程执行，渲染走 GPU 批量路径（{@link
 * com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleRenderer}），不再创建原版 Particle 对象。
 */
public final class VicParticleManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final VicParticleLifecycleBuckets<SingleParticle> singleBuckets =
            new VicParticleLifecycleBuckets<>();
    private static final List<ShapeParticleGroup> groups = new ArrayList<>();
    private static final List<TextParticleGroup> textGroups = new ArrayList<>();
    private static final List<ModelParticleGroup> modelGroups = new ArrayList<>();

    private static final int MAX_SINGLES = 65536;
    /** 单帧 flush 上限，防止命令块连发 hundreds of single 打满 VRAM。 */
    private static final int MAX_SINGLES_SPAWN_PER_FLUSH = 64;
    /** pending 队列上限；超出丢弃新 spawn 并打 warn。 */
    private static final int MAX_PENDING_SINGLES = 512;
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

    public static int liveSingleCount() {
        return singleBuckets.size();
    }

    public static int liveShapeGroupCount() {
        return groups.size();
    }

    public static int liveTextGroupCount() {
        return textGroups.size();
    }

    public static int liveModelGroupCount() {
        return modelGroups.size();
    }

    /** shape / text / model 组内存活粒子总数。 */
    public static int liveGroupedParticleCount() {
        return countShapeParticles();
    }

    public static void registerClientEvents() {
        ClientTickEvents.START_CLIENT_TICK.register(VicParticleManager::onClientTickStart);
        ClientTickEvents.END_CLIENT_TICK.register(VicParticleManager::onClientTickEnd);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> onClientStopping());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clearAll());
        ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, client) -> client.execute(VicParticleTextWarmup::warmupIfNeeded));
    }

    private static void onClientTickStart(Minecraft mc) {
        if (mc.level == null) {
            if (!singleBuckets.activeView().isEmpty()
                    || !groups.isEmpty()
                    || !textGroups.isEmpty()
                    || !modelGroups.isEmpty()) {
                clearAll();
            }
            return;
        }
        if (!cpuConfigLoaded) {
            VicParticleCpuConfig.loadFromDisk();
            cpuConfigLoaded = true;
        }
        gpuComputeDoneThisClientTick = false;
        synchronized (TICK_LOCK) {
            flushPendingSinglesLocked();
        }
        worldTick++;
        VicParticleAsyncTick.submit(VicParticleManager::runParallelTick);
    }

    private static void onClientTickEnd(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            // 混场 CPU tick 较慢时，先 flush 已到达的 single，避免等 awaitFrame 期间命令块 spawn 空窗
            flushPendingSinglesLocked();
        }
        VicParticleAsyncTick.awaitFrame();
        synchronized (TICK_LOCK) {
            flushPendingSinglesLocked();
            VicGpuComputePipeline.tickEndAndSync(singleBuckets);
            VicParticleRenderPack.buildAfterTick(worldTick);
            gpuComputeDoneThisClientTick = true;
        }
    }

    private static void runParallelTick() {
        long start = System.nanoTime();
        synchronized (TICK_LOCK) {
            runParallelTickLocked();
        }
        VicGpuPerformanceMonitor.recordCpuTickMs((System.nanoTime() - start) / 1_000_000.0);
    }

    private static void runParallelTickLocked() {
        VicParticleGlobalTickScheduler.tickSinglesAndGroups(
                singleBuckets, VicParticleObjectPools::releaseSingle, groups, textGroups, modelGroups);
    }

    public static void clearAll() {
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
        VicGpuMemoryManager.scheduleShrinkAfterClear();
        com.viccolor.viccolor.scriptengine.ScriptEmitterManager.getInstance().clearAll();
        VicParticleRenderPack.clear();
        worldTick = 0L;
    }

    private static void onClientStopping() {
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
     * 本 tick 的 GPU compute 是否已在客户端 tick END 执行完毕。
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
            VicGpuComputePipeline.syncLegacyGpuSimBeforeDraw(singleBuckets);
            if (VicGpuParticleSimPool.isCpuBufferDirty()) {
                VicGpuParticleSimPool.syncDirtyGpuSimInstancesForRender(singlesView());
            }
            VicGpuParticleSimPool.flushCpuBufferToGpuForDraw();
        }
    }

    /**
     * Iris ↔ 无光影 draw 路径切换：立即 readback GPU sim 并同步 instance（须在 Render 线程调用）。
     */
    public static void resyncGpuSimAfterDrawPathChange() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        synchronized (TICK_LOCK) {
            VicGpuComputePipeline.resyncLiveGpuSinglesAfterDrawPathChange(singleBuckets);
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
            if (pendingSingles.size() >= MAX_PENDING_SINGLES) {
                LOGGER.warn(
                        "VicColor single: pending queue full ({}), dropping spawn",
                        MAX_PENDING_SINGLES);
                return;
            }
            pendingSingles.add(msg);
            // 循环命令块：小批量立即生成，避免等 tick END / awaitFrame
            if (pendingSingles.size() <= 8) {
                flushPendingSinglesLocked();
            }
        }
    }

    private static void flushPendingSinglesLocked() {
        while (!pendingSingles.isEmpty()) {
            int toSpawn = Math.min(pendingSingles.size(), MAX_SINGLES_SPAWN_PER_FLUSH);
            for (int i = 0; i < toSpawn; i++) {
                spawnSingleLocked(pendingSingles.get(i));
            }
            pendingSingles.subList(0, toSpawn).clear();
            if (toSpawn < MAX_SINGLES_SPAWN_PER_FLUSH) {
                break;
            }
        }
    }

    private static void spawnSingleLocked(VicParticleNetworkMessages.VicParticleSingleSpawnMessage msg) {
        ensureSingleSpawnCapacity();

        VicParticleCompiledFormula ex;
        VicParticleCompiledFormula ey;
        VicParticleCompiledFormula ez;
        VicParticleSingleOrbitSpec orbitSpec = msg.orbitSpec();

        VicMotionModelLibrary.SinglePresetResolution preset =
                VicMotionModelLibrary.tryResolveSingle(
                        msg.exprCurrentX(),
                        msg.exprCurrentY(),
                        msg.exprCurrentZ(),
                        msg.originX(),
                        msg.originY(),
                        msg.originZ(),
                        msg.startX(),
                        msg.startY(),
                        msg.startZ(),
                        msg.speedScale(),
                        orbitSpec);
        if (preset != null) {
            ex = preset.motionX();
            ey = preset.motionY();
            ez = preset.motionZ();
            orbitSpec = preset.orbitSpec();
        } else {
            ex = VicParticleFormulaCache.motion(msg.exprCurrentX());
            ey = VicParticleFormulaCache.motion(msg.exprCurrentY());
            ez = VicParticleFormulaCache.motion(msg.exprCurrentZ());
        }
        VicParticleCompiledFormula cr = VicParticleFormulaCache.color(msg.exprColorR());
        VicParticleCompiledFormula cg = VicParticleFormulaCache.color(msg.exprColorG());
        VicParticleCompiledFormula cb = VicParticleFormulaCache.color(msg.exprColorB());
        VicParticleCompiledFormula ca = VicParticleFormulaCache.color(msg.exprColorA());
        VicParticleCompiledFormula ps = VicParticleFormulaCache.color(msg.exprParticleScale());
        if (preset == null
                && ex.isDefaultChannel()
                && ey.isDefaultChannel()
                && ez.isDefaultChannel()) {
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
                orbitSpec,
                ex,
                ey,
                ez,
                cr,
                cg,
                cb,
                ca,
                ps,
                preset != null);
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
            if (msg.drawDuration() != 0) {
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
                        msg.drawDuration(),
                        msg.fadeDuration());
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
                msg.transformSpec().resolve(ORIGIN_PIVOT, ORIGIN_PIVOT);
        VicParticleTextFacing.initTransform(
                transform,
                new VicParticleTextFacing.Spec(msg.facingYawRad(), msg.facingPitchRad()));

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
            VicParticleTransform.computeTextFinalWorldPosition(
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
        spawnPointDisplayFromSamples(msg, samples, true);
    }

    private static void spawnPointDisplayLocked(VicParticlePointDisplaySpawnMessage msg, boolean pointcloud) {
        List<VicParticleModelSample> samples =
                pointcloud
                        ? VicParticlePointcloudLoader.load(
                                msg.dataFile(), msg.modelScale(), msg.pointStep(), msg.maxPoints())
                        : VicParticleMeshModelLoader.load(
                                msg.dataFile(), msg.modelScale(), msg.pointStep(), msg.maxPoints());
        spawnPointDisplayFromSamples(msg, samples, pointcloud);
    }

    private static void spawnPointDisplayFromSamples(
            VicParticlePointDisplaySpawnMessage msg,
            List<VicParticleModelSample> samples,
            boolean snapRenderPositions) {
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
            mp.instance.snapWorldPosition(pos[0], pos[1], pos[2]);
            mp.instance.snapRender = snapRenderPositions;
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
