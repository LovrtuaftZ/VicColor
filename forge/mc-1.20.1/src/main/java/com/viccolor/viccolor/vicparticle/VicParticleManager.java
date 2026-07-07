package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.mixin.SingleQuadParticleAccessor;
import com.viccolor.viccolor.mixin.ParticleEngineAccessor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * 管理所有 VicColor 单粒子与粒子组；每客户端 tick 统一更新（{@link TickEvent.ClientTickEvent} START）。
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = com.viccolor.viccolor.VicColorMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VicParticleManager {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final List<SingleParticle> singles = new ArrayList<>();
    private static final List<ShapeParticleGroup> groups = new ArrayList<>();
    private static final List<TextParticleGroup> textGroups = new ArrayList<>();
    /** 追踪所有仍存活的托管原版粒子，用于与 ParticleEngine 对账。 */
    private static final Set<Particle> managedParticles =
            Collections.newSetFromMap(new IdentityHashMap<>());

    private static final int MAX_SINGLES = 4096;
    /** 所有 shape 采样点粒子总数上限（sampleRate 之和）。 */
    private static final int MAX_SHAPE_PARTICLES = 32768;
    /** 同时存在的 shape 组上限；超出时淘汰最早创建的组。 */
    private static final int MAX_ACTIVE_GROUPS = 64;
    private static final int ORPHAN_RECONCILE_INTERVAL = 100;
    private static final float END_ROD_UNIFORM_QUAD_SIZE = 0.075F;

    private static long worldTick;
    private static int reconcileCooldown;

    private VicParticleManager() {}

    public static long worldTick() {
        return worldTick;
    }

    @SubscribeEvent
    public static void onClientTickStart(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            // 回主菜单后 tick 仍运行；此前未清理会导致静态列表长期持有粒子与公式，内存只升不降。
            if (!singles.isEmpty() || !groups.isEmpty() || !textGroups.isEmpty()) {
                clearAll();
            }
            return;
        }
        tick();
    }

    /** 单人退出到标题、维度卸载、多人断开时立即释放托管粒子。 */
    @SubscribeEvent
    public static void onClientLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clearAll();
        }
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }

    private static void tick() {
        worldTick++;

        for (Iterator<SingleParticle> it = singles.iterator(); it.hasNext(); ) {
            SingleParticle s = it.next();
            if (!s.tick()) {
                it.remove();
            }
        }

        for (Iterator<ShapeParticleGroup> it = groups.iterator(); it.hasNext(); ) {
            ShapeParticleGroup g = it.next();
            if (!g.tick()) {
                it.remove();
            }
        }

        for (Iterator<TextParticleGroup> it = textGroups.iterator(); it.hasNext(); ) {
            TextParticleGroup g = it.next();
            if (!g.tick()) {
                it.remove();
            }
        }

        if (++reconcileCooldown >= ORPHAN_RECONCILE_INTERVAL) {
            reconcileCooldown = 0;
            reconcileOrphanParticles();
        }
    }

    public static void clearAll() {
        for (SingleParticle s : singles) {
            releaseManagedParticle(s.particle());
        }
        singles.clear();
        for (ShapeParticleGroup g : groups) {
            g.dispose();
        }
        groups.clear();
        for (TextParticleGroup g : textGroups) {
            g.dispose();
        }
        textGroups.clear();
        managedParticles.clear();
        VicParticleFormulaCache.clear();
        worldTick = 0L;
        reconcileCooldown = 0;
    }

    static void releaseManagedParticle(Particle particle) {
        if (particle == null) {
            return;
        }
        managedParticles.remove(particle);
        if (particle instanceof VicParticleAttach attach) {
            attach.viccolor$setVicHandle(null);
        }
        if (particle.isAlive()) {
            particle.remove();
        }
    }

    private static void trackManaged(Particle particle) {
        if (particle != null) {
            managedParticles.add(particle);
        }
    }

    private static int countShapeParticles() {
        int count = 0;
        for (ShapeParticleGroup group : groups) {
            count += group.liveParticleCount();
        }
        for (TextParticleGroup group : textGroups) {
            count += group.liveParticleCount();
        }
        return count;
    }

    private static boolean isReferencedByManager(Particle particle) {
        for (SingleParticle single : singles) {
            if (single.particle() == particle) {
                return true;
            }
        }
        for (ShapeParticleGroup group : groups) {
            if (group.containsParticle(particle)) {
                return true;
            }
        }
        for (TextParticleGroup group : textGroups) {
            if (group.containsParticle(particle)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 清除 ParticleEngine 中仍有 vic 句柄、但已不在 VicParticleManager 列表里的粒子
     * （跳过了原版 tick 时可能发生）。
     */
    private static void reconcileOrphanParticles() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.particleEngine == null) {
            return;
        }

        ParticleEngineAccessor engine = (ParticleEngineAccessor) mc.particleEngine;
        List<Particle> snapshot = new ArrayList<>();
        for (Queue<Particle> queue : engine.viccolor$getParticleQueues().values()) {
            snapshot.addAll(queue);
        }
        snapshot.addAll(engine.viccolor$getParticlesToAdd());

        for (Particle particle : snapshot) {
            if (!(particle instanceof VicParticleAttach attach)) {
                continue;
            }
            if (attach.viccolor$getVicHandle() == null) {
                continue;
            }
            if (!isReferencedByManager(particle)) {
                releaseManagedParticle(particle);
            }
        }

        for (Iterator<Particle> it = managedParticles.iterator(); it.hasNext(); ) {
            Particle particle = it.next();
            if (!particle.isAlive()) {
                it.remove();
                continue;
            }
            if (!isReferencedByManager(particle)) {
                releaseManagedParticle(particle);
                it.remove();
            }
        }
    }

    private static void configureManagedLifetime(Particle particle, int maxAge) {
        if (VicParticleAge.usesVicMaxAge(maxAge)) {
            particle.setLifetime(VicParticleAge.lifetimeFor(maxAge));
        }
    }

    private static void normalizeParticleSize(SimpleParticleType particleType, Particle particle) {
        if (particle == null || particleType != ParticleTypes.END_ROD) {
            return;
        }
        if (particle instanceof SingleQuadParticleAccessor accessor) {
            accessor.viccolor$setQuadSize(END_ROD_UNIFORM_QUAD_SIZE);
        }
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
        }
    }

    /** 为即将生成的 shape 腾出粒子与组名额（淘汰最早组，而非直接拒绝生成）。 */
    private static boolean ensureShapeSpawnCapacity(int sampleRate) {
        while (groups.size() + textGroups.size() >= MAX_ACTIVE_GROUPS) {
            disposeOldestGroup();
        }
        while (countShapeParticles() + sampleRate > MAX_SHAPE_PARTICLES
                && (!groups.isEmpty() || !textGroups.isEmpty())) {
            disposeOldestGroup();
        }
        if (countShapeParticles() + sampleRate > MAX_SHAPE_PARTICLES) {
            LOGGER.warn(
                    "VicColor shape: particle cap {} still exceeded after eviction (need {})",
                    MAX_SHAPE_PARTICLES,
                    sampleRate);
            return false;
        }
        return true;
    }

    /** 循环命令方块每 tick 新建 single 时，超出上限则淘汰最早的一个。 */
    private static void ensureSingleSpawnCapacity() {
        while (singles.size() >= MAX_SINGLES) {
            SingleParticle oldest = singles.remove(0);
            releaseManagedParticle(oldest.particle());
        }
    }

    private static final double[] ORIGIN_PIVOT = {0d, 0d, 0d};

  public static void spawnSingle(VicParticleNetworkMessages.VicParticleSingleSpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.particleEngine == null) {
            return;
        }
        ParticleEngine engine = mc.particleEngine;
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
        Particle p = engine.createParticle(
                msg.particleType(), msg.startX(), msg.startY(), msg.startZ(), 0d, 0d, 0d);
        if (p == null) {
            return;
        }
        normalizeParticleSize(msg.particleType(), p);
        configureManagedLifetime(p, msg.maxAge());
        SingleParticle sp =
            new SingleParticle(
                msg.particleType(),
                p,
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
        if (p instanceof VicParticleAttach attach) {
            attach.viccolor$setVicHandle(sp);
        }
        trackManaged(p);
        VicParticleColor.apply(p, sp.r, sp.g, sp.b, sp.a);
        singles.add(sp);
    }

    public static void spawnShape(VicParticleNetworkMessages.VicParticleShapeSpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.particleEngine == null) {
            return;
        }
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

        ParticleEngine engine = mc.particleEngine;
        List<ShapeParticle> list = new ArrayList<>(msg.sampleRate());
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

            Particle p = engine.createParticle(msg.particleType(), pos[0], pos[1], pos[2], 0d, 0d, 0d);
            if (p == null) {
                continue;
            }
            normalizeParticleSize(msg.particleType(), p);
            configureManagedLifetime(p, msg.maxAge());
            double pathProgress =
                    VicParticleShapeDraw.pathProgressFromTSample(
                            t_sample, msg.sampleStart(), msg.sampleEnd());
            ShapeParticle sp = new ShapeParticle(msg.particleType(), p, i, t_sample, pathProgress);
            if (p instanceof VicParticleAttach attach) {
                attach.viccolor$setVicHandle(sp);
            }
            trackManaged(p);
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
        if (msg.drawDuration() > 0) {
            for (ShapeParticle sp : list) {
                VicParticleColor.applyHidden(sp.particle());
            }
        }
        groups.add(group);
    }

    public static void spawnText(VicParticleNetworkMessages.VicParticleTextSpawnMessage msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.particleEngine == null) {
            return;
        }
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
                    VicParticlePivotUtil.geometricCenterFromTextSamples(samples), ORIGIN_PIVOT);

        ParticleEngine engine = mc.particleEngine;
        List<TextParticle> list = new ArrayList<>(samples.size());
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

            Particle p = engine.createParticle(msg.particleType(), pos[0], pos[1], pos[2], 0d, 0d, 0d);
            if (p == null) {
                continue;
            }
            normalizeParticleSize(msg.particleType(), p);
            configureManagedLifetime(p, msg.maxAge());
            TextParticle tp = new TextParticle(
                    msg.particleType(),
                    p,
                    sample.localX(),
                    sample.localY(),
                    sample.localZ(),
                    sample.sampleIndex(),
                    sample.tSample(),
                    sample.pathProgress());
            if (p instanceof VicParticleAttach attach) {
                attach.viccolor$setVicHandle(tp);
            }
            trackManaged(p);
            list.add(tp);
        }

        if (list.isEmpty()) {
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
        if (msg.drawDuration() > 0) {
            for (TextParticle tp : list) {
                VicParticleColor.applyHidden(tp.particle());
            }
        }
        textGroups.add(group);
    }
}
