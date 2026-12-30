// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;
import org.slf4j.Logger;

/**
 * Emitter Script Runtime：管理活动发射器。
 *
 * <p>仿真步在 {@link ScriptSimClock} 中按独立 {@code scriptSimHz} 推进；Refresh 由
 * {@link com.viccolor.viccolor.vicparticle.refresh.VicRefreshPointRenderer} 每渲染帧更新。
 */
public final class ScriptEmitterManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_EMITTERS = 256;
    private static final ScriptEmitterManager INSTANCE = new ScriptEmitterManager();
    private static final long REFRESH_EMIT_TIMEOUT_MS = 3000L;

    private final List<ScriptEmitter> emitters = new ArrayList<>();
    private final List<PendingEffectSpawn> pendingSpawns = new ArrayList<>();
    private boolean emitJobInFlight;
    private int lastSyncRenderFrame = -1;

    private ScriptEmitterManager() {}

    public static ScriptEmitterManager getInstance() {
        return INSTANCE;
    }

    public List<ScriptEmitter> view() {
        return Collections.unmodifiableList(emitters);
    }

    public int pendingSpawnCount() {
        return pendingSpawns.size();
    }

    public boolean isEmitJobInFlight() {
        return emitJobInFlight;
    }

    public void addEmitter(ScriptEmitter emitter) {
        while (emitters.size() >= MAX_EMITTERS) {
            emitters.remove(0);
        }
        emitters.add(emitter);
    }

    /** Forget both the old refresh template and simulated particles when the source changes. */
    void invalidate(String id, boolean remove) {
        if (remove) pendingSpawns.removeIf(spawn -> id.equals(ScriptEffectPaths.normalizeId(spawn.effectId())));
        emitters.removeIf(emitter -> {
            if (!id.equals(emitter.effectId())) return false;
            ParticleRuntime.getInstance().removeEmitter(emitter.emitterId());
            RefreshParticleStore.getInstance().remove(emitter.emitterId());
            emitter.setEmitMode(ParticleEmitMode.UNKNOWN);
            emitter.setStaticCompiled(false);
            return remove;
        });
    }

    public void clearEmitters() {
        emitters.clear();
        emitJobInFlight = false;
    }

    public void tickMaintenance() {
        flushPendingSpawnsIfReady();
        removeExpiredEmitters();

        ScriptEngineState engineState = ScriptManager.getInstance().state();
        if (engineState == ScriptEngineState.FAILED && !emitters.isEmpty()) {
            LOGGER.warn(
                    "VicColor Script Engine unavailable; clearing {} active emitters",
                    emitters.size());
            clearEmitters();
        }
    }

    public void runSimulationStep(long scriptTick) {
        ScriptManager scriptManager = ScriptManager.getInstance();
        if (scriptManager.state() == ScriptEngineState.READY
                && !emitters.isEmpty()
                && !emitJobInFlight) {
            submitEmitJob(scriptTick);
        }
        if (ParticleRuntime.getInstance().hasSimulatedParticles()) {
            ParticleRuntime.getInstance().tickAll();
        }
    }

    public void spawnEffect(
            String effectId,
            SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            int maxTicks) {
        ScriptManager scriptManager = ScriptManager.getInstance();
        ScriptEngineState engineState = scriptManager.state();

        if (engineState == ScriptEngineState.WARMING_UP
                || engineState == ScriptEngineState.RELOADING
                || engineState == ScriptEngineState.IDLE) {
            enqueuePendingSpawn(effectId, particleType, originX, originY, originZ, maxTicks);
            scriptManager.requestWarmupIfNeeded();
            notifyWarmingUp();
            return;
        }

        if (engineState == ScriptEngineState.FAILED) {
            LOGGER.warn(
                    "VicColor script effect '{}' skipped: Script Engine unavailable{}",
                    effectId,
                    scriptManager.unavailableReason().map(reason -> ": " + reason).orElse(""));
            return;
        }

        activateSpawn(effectId, particleType, originX, originY, originZ, maxTicks);
    }

    public void flushPendingSpawnsIfReady() {
        if (pendingSpawns.isEmpty()) {
            return;
        }
        if (ScriptManager.getInstance().state() != ScriptEngineState.READY) {
            return;
        }
        List<PendingEffectSpawn> batch = List.copyOf(pendingSpawns);
        pendingSpawns.clear();
        for (PendingEffectSpawn pending : batch) {
            activateSpawn(
                    pending.effectId(),
                    pending.particleType(),
                    pending.originX(),
                    pending.originY(),
                    pending.originZ(),
                    pending.maxTicks());
        }
        if (!batch.isEmpty()) {
            LOGGER.info("VicColor Script Engine: activated {} queued effect spawn(s)", batch.size());
        }
    }

    public void clearAll() {
        clearEmitters();
        pendingSpawns.clear();
        ParticleRuntime.getInstance().clear();
        lastSyncRenderFrame = -1;
        ScriptSimClock.reset();
        com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate.reset();
    }

    private void removeExpiredEmitters() {
        Iterator<ScriptEmitter> iterator = emitters.iterator();
        while (iterator.hasNext()) {
            ScriptEmitter emitter = iterator.next();
            if (emitter.isExpired()) {
                RefreshParticleStore.getInstance().remove(emitter.emitterId());
                iterator.remove();
            }
        }
    }

    private void submitEmitJob(long scriptTick) {
        int simHz = ScriptSimSettings.simHz();
        List<EmitterSnapshot> snapshots = new ArrayList<>();
        for (ScriptEmitter emitter : emitters) {
            if (ScriptManager.getInstance().consent().waiting(emitter.effectId())) continue;
            if (emitter.emitMode() != ParticleEmitMode.SIMULATED || emitter.isStaticCompiled()) {
                continue;
            }
            if (!com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate.shouldSimulateEmitter(
                    emitter.emitterId())) {
                continue;
            }
            snapshots.add(
                    new EmitterSnapshot(
                            emitter.emitterId(),
                            emitter.effectId(),
                            emitter.particleType(),
                            emitter.originX(),
                            emitter.originY(),
                            emitter.originZ(),
                            emitter.maxTicks(),
                            emitter.age(),
                            emitter.seed(),
                            scriptTick,
                            simHz));
        }
        if (snapshots.isEmpty()) {
            return;
        }
        EmitTickBatch batch = new EmitTickBatch(List.copyOf(snapshots));
        emitJobInFlight = true;
        ScriptManager.getInstance()
                .submitEmitTick(
                        batch,
                        result -> {
                            applyEmitResult(batch, result);
                            emitJobInFlight = false;
                        });
    }

    /** 渲染边界：Refresh 模板 Java 更新；仅无模板时阻塞 Python 一次。 */
    public void syncEmitRefreshBeforeRender(int frameSerial) {
        if (frameSerial == lastSyncRenderFrame || emitters.isEmpty()) {
            return;
        }
        lastSyncRenderFrame = frameSerial;

        RefreshParticleStore store = RefreshParticleStore.getInstance();
        double wallSeconds = ScriptSimSettings.elapsedWallSeconds();
        List<EmitterSnapshot> needPython = new ArrayList<>();

        for (ScriptEmitter emitter : emitters) {
            if (ScriptManager.getInstance().consent().waiting(emitter.effectId())) continue;
            if (emitter.emitMode() == ParticleEmitMode.SIMULATED) {
                continue;
            }
            if (!com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate.shouldSimulateEmitter(
                    emitter.emitterId())) {
                continue;
            }

            long emitterId = emitter.emitterId();

            if (!store.hasTemplate(emitterId)) {
                needPython.add(buildRefreshSnapshot(emitter, ScriptSimClock.scriptTick()));
                continue;
            }

            if (emitter.emitMode() == ParticleEmitMode.UNKNOWN) {
                emitter.setEmitMode(ParticleEmitMode.REFRESH);
            }

            store.applyTemplateFrame(
                    emitterId,
                    emitter.originX(),
                    emitter.originY(),
                    emitter.originZ(),
                    wallSeconds);
        }

        if (needPython.isEmpty()) {
            return;
        }

        ScriptManager scriptManager = ScriptManager.getInstance();
        if (scriptManager.state() != ScriptEngineState.READY) {
            return;
        }

        EmitTickResult result =
                scriptManager.executeEmitTickBlocking(
                        new EmitTickBatch(List.copyOf(needPython)), REFRESH_EMIT_TIMEOUT_MS);
        if (result == null || result.outputs().isEmpty()) {
            return;
        }

        applyRefreshSyncResult(needPython, result, wallSeconds);
    }

    private EmitterSnapshot buildRefreshSnapshot(ScriptEmitter emitter, long scriptTick) {
        return new EmitterSnapshot(
                emitter.emitterId(),
                emitter.effectId(),
                emitter.particleType(),
                emitter.originX(),
                emitter.originY(),
                emitter.originZ(),
                emitter.maxTicks(),
                emitter.age(),
                emitter.seed(),
                scriptTick,
                ScriptSimSettings.simHz());
    }

    private void applyRefreshSyncResult(
            List<EmitterSnapshot> snapshots, EmitTickResult result, double wallSeconds) {
        List<EmitterEmitOutput> outputs = result.outputs();
        int count = Math.min(snapshots.size(), outputs.size());

        for (int index = 0; index < count; index++) {
            EmitterSnapshot snapshot = snapshots.get(index);
            EmitterEmitOutput output = outputs.get(index);
            ScriptEmitter emitter = findEmitter(output.emitterId());
            if (emitter == null || emitter.emitterId() != snapshot.emitterId()) {
                continue;
            }

            List<ParticleSpawnCommand> spawns = output.spawns();
            if (spawns.isEmpty()) {
                continue;
            }

            if (emitter.emitMode() == ParticleEmitMode.UNKNOWN) {
                emitter.setEmitMode(
                        isRefreshFrame(emitter.effectId(), spawns)
                                ? ParticleEmitMode.REFRESH
                                : ParticleEmitMode.SIMULATED);
            }

            if (emitter.emitMode() == ParticleEmitMode.REFRESH) {
                compileRefreshTemplate(emitter, spawns, wallSeconds);
            } else {
                ParticleRuntime.getInstance()
                        .spawnFromEmitter(
                                emitter.emitterId(),
                                emitter.particleType(),
                                emitter.originX(),
                                emitter.originY(),
                                emitter.originZ(),
                                spawns,
                                RefreshEffectRegistry.isBulkStaticPattern(spawns));
            }

            emitter.advanceAge();
        }
    }

    private void applyEmitResult(EmitTickBatch batch, EmitTickResult result) {
        if (result == null || result.outputs().isEmpty()) {
            return;
        }

        List<EmitterSnapshot> snapshots = batch.snapshots();
        List<EmitterEmitOutput> outputs = result.outputs();
        int count = Math.min(snapshots.size(), outputs.size());
        double wallSeconds = ScriptSimSettings.elapsedWallSeconds();

        for (int index = 0; index < count; index++) {
            EmitterSnapshot snapshot = snapshots.get(index);
            EmitterEmitOutput output = outputs.get(index);
            ScriptEmitter emitter = findEmitter(output.emitterId());
            if (emitter == null || emitter.emitterId() != snapshot.emitterId()) {
                continue;
            }

            List<ParticleSpawnCommand> spawns = output.spawns();
            if (spawns.isEmpty()) {
                emitter.advanceAge();
                continue;
            }

            if (emitter.emitMode() == ParticleEmitMode.UNKNOWN) {
                emitter.setEmitMode(
                        isRefreshFrame(emitter.effectId(), spawns)
                                ? ParticleEmitMode.REFRESH
                                : ParticleEmitMode.SIMULATED);
            }

            if (emitter.emitMode() == ParticleEmitMode.REFRESH) {
                compileRefreshTemplate(emitter, spawns, wallSeconds);
            } else {
                ParticleRuntime.getInstance()
                        .spawnFromEmitter(
                                emitter.emitterId(),
                                emitter.particleType(),
                                emitter.originX(),
                                emitter.originY(),
                                emitter.originZ(),
                                spawns,
                                RefreshEffectRegistry.isBulkStaticPattern(spawns));
            }
            emitter.advanceAge();
        }
    }

    private void compileRefreshTemplate(
            ScriptEmitter emitter, List<ParticleSpawnCommand> spawns, double wallSeconds) {
        RefreshParticleStore store = RefreshParticleStore.getInstance();
        double spinY = RefreshEffectRegistry.spinYRadPerSec(emitter.effectId());
        double captureAngle = wallSeconds * spinY;
        store.captureTemplate(
                emitter.emitterId(),
                emitter.originX(),
                emitter.originY(),
                emitter.originZ(),
                spawns,
                spinY,
                captureAngle);
        emitter.setEmitMode(ParticleEmitMode.REFRESH);
        if (VicGpuComputeConfig.enableScriptStaticCompile()
                && (RefreshEffectRegistry.isRegisteredRefreshEffect(emitter.effectId())
                        || isStaticRefreshSnapshot(spawns))) {
            emitter.setStaticCompiled(true);
            LOGGER.info(
                    "VicColor script static compile: {} refresh points={}",
                    emitter.effectId(),
                    spawns.size());
        }
    }

    /** lifetime 全 0/1 且无 per-particle 寿命动画的 Refresh 模板，可跳过 Python emit tick。 */
    private static boolean isStaticRefreshSnapshot(List<ParticleSpawnCommand> spawns) {
        if (spawns.isEmpty()) {
            return false;
        }
        boolean allLifetimeOne = true;
        boolean allLifetimeZero = true;
        for (ParticleSpawnCommand command : spawns) {
            if (command.lifetime != 1) {
                allLifetimeOne = false;
            }
            if (command.lifetime != 0) {
                allLifetimeZero = false;
            }
        }
        return allLifetimeOne || (allLifetimeZero && RefreshEffectRegistry.isBulkStaticPattern(spawns));
    }

    private static boolean isRefreshFrame(String effectId, List<ParticleSpawnCommand> spawns) {
        if (spawns.isEmpty()) {
            return false;
        }
        // 已注册 Y 自转 Refresh 特效（如 sphere3 / perfect_sphere）。
        if (RefreshEffectRegistry.isRegisteredRefreshEffect(effectId)) {
            return true;
        }
        boolean allLifetimeOne = true;
        boolean allLifetimeZero = true;
        for (ParticleSpawnCommand command : spawns) {
            if (command.lifetime != 1) {
                allLifetimeOne = false;
            }
            if (command.lifetime != 0) {
                allLifetimeZero = false;
            }
        }
        if (allLifetimeOne) {
            return true;
        }
        // 压测/静态点阵（lifetime=0、无 per-particle 动画）可走 Refresh 模板。
        if (allLifetimeZero && RefreshEffectRegistry.isBulkStaticPattern(spawns)) {
            return true;
        }
        // sphere / heart_enhanced 等含 ctx.time 动画且 lifetime>1 的须 Simulated 逐 tick emit。
        return false;
    }

    private ScriptEmitter findEmitter(long emitterId) {
        for (ScriptEmitter emitter : emitters) {
            if (emitter.emitterId() == emitterId) {
                return emitter;
            }
        }
        return null;
    }

    /** 同 effect + 同坐标重复执行时替换旧发射器；不同坐标可并存。 */
    private void removeEmittersForEffectAtLocation(
            String normalizedEffectId, double originX, double originY, double originZ) {
        Iterator<ScriptEmitter> iterator = emitters.iterator();
        while (iterator.hasNext()) {
            ScriptEmitter emitter = iterator.next();
            if (!emitter.effectId().equals(normalizedEffectId)) {
                continue;
            }
            if (!sameOrigin(emitter, originX, originY, originZ)) {
                continue;
            }
            ParticleRuntime.getInstance().removeEmitter(emitter.emitterId());
            RefreshParticleStore.getInstance().remove(emitter.emitterId());
            iterator.remove();
        }
    }

    private static boolean sameOrigin(
            ScriptEmitter emitter, double originX, double originY, double originZ) {
        return emitter.originX() == originX
                && emitter.originY() == originY
                && emitter.originZ() == originZ;
    }

    private void enqueuePendingSpawn(
            String effectId,
            SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            int maxTicks) {
        while (pendingSpawns.size() >= VicColorScriptConfig.maxPendingSpawns()) {
            pendingSpawns.remove(0);
        }
        pendingSpawns.add(
                new PendingEffectSpawn(
                        effectId, particleType, originX, originY, originZ, maxTicks));
        LOGGER.debug("Queued a script effect for warmup");
    }

    private void activateSpawn(
            String effectId,
            SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            int maxTicks) {
        removeEmittersForEffectAtLocation(
                ScriptEffectPaths.normalizeId(effectId), originX, originY, originZ);
        long seed =
                Double.doubleToLongBits(originX)
                        ^ Double.doubleToLongBits(originY)
                        ^ Double.doubleToLongBits(originZ)
                        ^ effectId.hashCode();
        addEmitter(
                new ScriptEmitter(
                        effectId, particleType, originX, originY, originZ, maxTicks, seed));
        ScriptManager.getInstance().preloadEffectAsync(effectId);

    }

    private static void notifyWarmingUp() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        mc.player.displayClientMessage(
                net.minecraft.network.chat.Component.translatable(
                        "commands.viccolor.script.warming_up"),
                true);
    }
}
