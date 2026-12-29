package com.viccolor.viccolor.scriptengine;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.HostAccess;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.Value;
import org.slf4j.Logger;

/**
 * VicColor Script Engine — GraalPy 运行时管理器。
 *
 * <p>阶段三：Graal 磁盘缓存、mtime 增量热重载、配置化预热与预编译。
 */
public final class ScriptManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ScriptManager INSTANCE = new ScriptManager();

    private static final String SHARED_RUNTIME_BOOTSTRAP =
            """
            import math
            if not hasattr(math, 'tau'):
                math.tau = 2 * math.pi
            import types
            _effects = {}

            def load_effect(effect_id, source_code, filename):
                mod = types.ModuleType('viccolor_effect_' + str(effect_id))
                exec(compile(source_code, filename, 'exec'), mod.__dict__)
                emit = getattr(mod, 'emit', None)
                if emit is None or not callable(emit):
                    raise ValueError("Effect '" + str(effect_id) + "' must define emit(ctx)")
                _effects[str(effect_id)] = emit
                return emit

            def unload_effect(effect_id):
                _effects.pop(str(effect_id), None)

            def clear_effects():
                _effects.clear()
            """;

    private final Map<String, LoadedEffect> effects = new LinkedHashMap<>();
    private final AtomicReference<ScriptEngineState> state =
            new AtomicReference<>(ScriptEngineState.IDLE);
    private final AtomicReference<String> unavailableReason = new AtomicReference<>();

    private volatile Engine engine;
    private volatile Context sharedContext;
    private volatile Value loadEffectFn;
    private volatile Value unloadEffectFn;
    private volatile Value clearEffectsFn;
    private ExecutorService worker;
    // Never close a Graal context on the render thread while the worker is evaluating it.
    // A disconnect invalidates callbacks immediately and queues disposal ahead of the next world.
    private volatile long generation;
    private long workerGeneration;
    private Consumer<Runnable> mainThreadScheduler = Runnable::run;
    private BooleanSupplier graalEngineCacheEnabled = () -> true;

    private ScriptManager() {}

    public static ScriptManager getInstance() {
        return INSTANCE;
    }

    /** 客户端注册：将回调调度到 Minecraft 主线程。 */
    public void bindMainThreadScheduler(Consumer<Runnable> scheduler) {
        this.mainThreadScheduler = scheduler != null ? scheduler : Runnable::run;
    }

    /** 客户端注册：是否启用 Graal {@code engine.Cache}（读取配置）。 */
    public void bindGraalEngineCacheEnabled(BooleanSupplier supplier) {
        this.graalEngineCacheEnabled = supplier != null ? supplier : () -> true;
    }

    public ScriptEngineState state() {
        return state.get();
    }

    public boolean isAvailable() {
        return state.get() == ScriptEngineState.READY;
    }

    public Optional<String> unavailableReason() {
        String reason = unavailableReason.get();
        return reason == null || reason.isBlank() ? Optional.empty() : Optional.of(reason);
    }

    /** 若尚未启动则请求后台预热（幂等）。 */
    public synchronized void requestWarmupIfNeeded() {
        if (state.compareAndSet(ScriptEngineState.IDLE, ScriptEngineState.WARMING_UP)) {
            startWarmupWorker();
        }
    }

    /** 进世界后主动触发后台预热。 */
    public synchronized void startWarmupAsync(Runnable onReadyMainThread) {
        if (!state.compareAndSet(ScriptEngineState.IDLE, ScriptEngineState.WARMING_UP)) {
            if (state.get() == ScriptEngineState.READY && onReadyMainThread != null) {
                callback(generation, onReadyMainThread);
            }
            return;
        }
        startWarmupWorker(onReadyMainThread);
    }

    /** 后台预编译指定特效（非阻塞，仅 worker 线程访问 GraalPy）。 */
    public synchronized void preloadEffectAsync(String effectId) {
        if (state.get() != ScriptEngineState.READY) {
            return;
        }
        String normalized = ScriptEffectPaths.normalizeId(effectId);
        submit(() -> loadEffectOnWorker(normalized));
    }

    /** 后台预编译 effects 目录下全部脚本（非阻塞）。 */
    public synchronized void preloadAllEffectsAsync() {
        if (state.get() != ScriptEngineState.READY) {
            return;
        }
        submit(this::preloadAllEffectsOnWorker);
    }

    /**
     * 在 worker 线程执行整批 {@code emit(ctx)}，完成后于主线程回调结果。
     * 调用方须保证 {@code onCompleteMainThread} 中的 GPU/粒子操作在主线程执行。
     */
    public synchronized void submitEmitTick(EmitTickBatch batch, Consumer<EmitTickResult> onCompleteMainThread) {
        if (state.get() != ScriptEngineState.READY || batch == null || batch.snapshots().isEmpty()) {
            return;
        }
        submit(
                () -> {
                    EmitTickResult result = executeEmitTickOnWorker(batch);
                    if (onCompleteMainThread != null) {
                        callback(workerGeneration, () -> onCompleteMainThread.accept(result));
                    }
                });
    }

    /**
     * 阻塞直至 worker 完成 emit（渲染边界 refresh 路径）。超时返回 {@code null}，保留上一帧缓冲。
     */
    public EmitTickResult executeEmitTickBlocking(EmitTickBatch batch, long timeoutMillis) {
        if (state.get() != ScriptEngineState.READY || batch == null || batch.snapshots().isEmpty()) {
            return null;
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<EmitTickResult> resultRef = new AtomicReference<>();
        long token = generation;
        synchronized (this) {
            if (state.get() != ScriptEngineState.READY || token != generation) return null;
            ensureWorker();
            worker.execute(() -> {
                    try {
                        if (generation == token) {
                            workerGeneration = token;
                            resultRef.set(executeEmitTickOnWorker(batch));
                        }
                    } finally {
                        latch.countDown();
                    }
            });
        }
        try {
            if (!latch.await(Math.max(1L, timeoutMillis), TimeUnit.MILLISECONDS)) {
                LOGGER.warn(
                        "VicColor Script Engine: refresh emit timed out after {} ms ({} snapshot(s))",
                        timeoutMillis,
                        batch.snapshots().size());
                return null;
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        }
        return generation == token ? resultRef.get() : null;
    }

    private EmitTickResult executeEmitTickOnWorker(EmitTickBatch batch) {
        List<EmitterEmitOutput> outputs = new ArrayList<>(batch.snapshots().size());
        for (EmitterSnapshot snapshot : batch.snapshots()) {
            outputs.add(executeSnapshotOnWorker(snapshot));
        }
        return new EmitTickResult(List.copyOf(outputs));
    }

    private void startWarmupWorker() {
        startWarmupWorker(null);
    }

    private void startWarmupWorker(Runnable onReadyMainThread) {
        submit(
                () -> {
                    long startNanos = System.nanoTime();
                    try {
                        warmupRuntimeInternal();
                        if (!publish(ScriptEngineState.READY, null)) return;
                        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
                        LOGGER.info(
                                "VicColor Script Engine runtime warmed up in {} ms (shared context, worker emit)",
                                elapsedMs);
                        if (onReadyMainThread != null) {
                            callback(workerGeneration, onReadyMainThread);
                        }
                    } catch (Throwable throwable) {
                        failWarmup(throwable);
                    }
                });
    }

    private void warmupRuntimeInternal() throws IOException {
        engine = createEngine();
        ScriptEffectPaths.ensureEffectsDirectory();
        initSharedContext();
        long verifyStart = System.nanoTime();
        sharedContext.eval(Source.create("python", "1 + 1"));
        LOGGER.info(
                "VicColor Script Engine Python probe OK ({} ms)",
                (System.nanoTime() - verifyStart) / 1_000_000L);
    }

    private Engine createEngine() throws IOException {
        Engine.Builder builder =
                Engine.newBuilder().option("engine.WarnInterpreterOnly", "false");
        if (graalEngineCacheEnabled.getAsBoolean()) {
            ScriptEngineCachePaths.ensureEngineCacheDirectory();
            String cachePath =
                    ScriptEngineCachePaths.engineCacheDirectory().toAbsolutePath().toString();
            try {
                builder.option("engine.Cache", cachePath);
                Engine cached = builder.build();
                LOGGER.info("VicColor Script Engine Graal cache enabled: {}", cachePath);
                return cached;
            } catch (IllegalArgumentException unsupported) {
                LOGGER.warn(
                        "VicColor Script Engine: engine.Cache is not supported by this GraalVM build ({}); continuing without disk cache",
                        unsupported.getMessage());
            }
        }
        return builder.build();
    }

    private void initSharedContext() {
        closeSharedContext();
        sharedContext =
                Context.newBuilder("python")
                        .engine(engine)
                        .allowHostAccess(HostAccess.ALL)
                        .allowIO(false)
                        .build();
        sharedContext.eval(Source.create("python", SHARED_RUNTIME_BOOTSTRAP));
        Value bindings = sharedContext.getBindings("python");
        loadEffectFn = bindings.getMember("load_effect");
        unloadEffectFn = bindings.getMember("unload_effect");
        clearEffectsFn = bindings.getMember("clear_effects");
    }

    private void failWarmup(Throwable throwable) {
        if (!publish(ScriptEngineState.FAILED, throwable.getMessage())) return;
        synchronized (this) {
            effects.clear();
        }
        clearEffectsOnWorkerUnsafe();
        closeSharedContext();
        if (engine != null) {
            try {
                engine.close();
            } catch (Throwable ignored) {
                // 关闭失败时忽略
            }
            engine = null;
        }
        LOGGER.error(
                "VicColor Script Engine failed to warm up; Python effects are disabled",
                throwable);
    }

    /** @deprecated 使用 {@link #startWarmupAsync}；保留供同步回退。 */
    public void initialize() {
        java.util.concurrent.Future<?> ready;
        synchronized (this) {
            if (state.get() == ScriptEngineState.READY || state.get() == ScriptEngineState.WARMING_UP
                    || state.get() == ScriptEngineState.RELOADING) return;
            state.set(ScriptEngineState.WARMING_UP);
            startWarmupWorker();
            ready = worker.submit(() -> {});
        }
        try {
            ready.get();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException ex) {
            throw new IllegalStateException(ex.getCause());
        }
    }

    public synchronized List<String> loadedEffectIds() {
        return List.copyOf(effects.keySet());
    }

    public synchronized int loadedCount() {
        return effects.size();
    }

    public synchronized void reloadAllEffectsAsync(Runnable onCompleteMainThread) {
        ScriptEngineState current = state.get();
        if (current != ScriptEngineState.READY && current != ScriptEngineState.FAILED) {
            return;
        }
        if (!state.compareAndSet(current, ScriptEngineState.RELOADING)) {
            return;
        }
        submit(
                () -> {
                    long startNanos = System.nanoTime();
                    try {
                        if (sharedContext == null) {
                            warmupRuntimeInternal();
                        }
                        ScriptEffectPaths.ensureEffectsDirectory();
                        ReloadStats stats = reloadChangedEffectsOnWorker();
                        if (!publish(ScriptEngineState.READY, null)) return;
                        LOGGER.info(
                                "VicColor Script Engine: reloaded {} effects ({} recompiled, {} unchanged, {} ms)",
                                stats.loadedCount(),
                                stats.recompiledCount(),
                                stats.unchangedCount(),
                                (System.nanoTime() - startNanos) / 1_000_000L);
                        if (onCompleteMainThread != null) {
                            callback(workerGeneration, onCompleteMainThread);
                        }
                    } catch (Throwable throwable) {
                        failWarmup(throwable);
                    }
                });
    }

    public synchronized void shutdown() {
        if (state.get() == ScriptEngineState.IDLE) return;
        long closed = ++generation;
        effects.clear();
        state.set(ScriptEngineState.IDLE);
        unavailableReason.set(null);
        if (worker != null) worker.execute(() -> disposeOnWorker(closed));
    }

    private void disposeOnWorker(long closed) {
        synchronized (this) {
            effects.clear();
        }
        closeSharedContext();
        if (engine != null) {
            try {
                engine.close();
            } catch (Throwable ignored) {
                // 关闭失败时忽略
            }
            engine = null;
        }
        loadEffectFn = null;
        unloadEffectFn = null;
        clearEffectsFn = null;
        synchronized (this) {
            // No new world has requested a worker in the meantime.
            if (generation == closed && state.get() == ScriptEngineState.IDLE && worker != null) {
                worker.shutdown();
                worker = null;
            }
        }
    }

    private EmitterEmitOutput executeSnapshotOnWorker(EmitterSnapshot snapshot) {
        String normalized = ScriptEffectPaths.normalizeId(snapshot.effectId());
        if (!loadEffectOnWorker(normalized)) {
            return new EmitterEmitOutput(snapshot.emitterId(), List.of());
        }

        LoadedEffect effect;
        synchronized (this) {
            effect = effects.get(normalized);
        }
        if (effect == null) {
            return new EmitterEmitOutput(snapshot.emitterId(), List.of());
        }

        double time = ScriptSimSettings.elapsedWallSeconds();
        EmitterContext ctx =
                new EmitterContext(
                        snapshot.originX(),
                        snapshot.originY(),
                        snapshot.originZ(),
                        time,
                        snapshot.scriptTick(),
                        snapshot.age(),
                        snapshot.simHz(),
                        snapshot.seed() ^ snapshot.scriptTick());
        try {
            effect.emitFunction().execute(ctx);
        } catch (PolyglotException exception) {
            if (exception.isGuestException()) {
                LOGGER.error(
                        "VicColor effect '{}' Python error: {}",
                        normalized,
                        exception.getMessage());
            } else {
                LOGGER.error(
                        "VicColor effect '{}' emit failed: {}", normalized, exception.getMessage());
            }
        }
        return new EmitterEmitOutput(snapshot.emitterId(), ctx.drainSpawns());
    }

    private void preloadAllEffectsOnWorker() {
        int loaded = 0;
        for (String id : ScriptEffectPaths.scanEffectIds()) {
            if (loadEffectOnWorker(ScriptEffectPaths.normalizeId(id))) {
                loaded++;
            }
        }
        LOGGER.info("VicColor Script Engine: preloaded {} effect script(s)", loaded);
    }

    private boolean loadEffectOnWorker(String normalized) {
        Optional<ScriptEffectPaths.EffectSource> sourceOpt =
                ScriptEffectPaths.resolveEffectSource(normalized);
        if (sourceOpt.isEmpty()) {
            LOGGER.warn("VicColor effect not found: {}", normalized);
            return false;
        }
        ScriptEffectPaths.EffectSource source = sourceOpt.get();

        try {
            synchronized (this) {
                LoadedEffect existing = effects.get(normalized);
                if (existing != null
                        && fileTimesEqual(existing.lastModified(), source.lastModified())) {
                    return true;
                }
            }

            long compileStart = System.nanoTime();
            LoadedEffect compiled = compileEffectOnWorker(normalized, source);
            unloadEffectOnWorkerUnsafe(normalized);
            synchronized (this) {
                if (workerGeneration != generation) return false;
                effects.put(normalized, compiled);
            }
            LOGGER.debug(
                    "VicColor effect '{}' compiled on worker ({} ms)",
                    normalized,
                    (System.nanoTime() - compileStart) / 1_000_000L);
            return true;
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to load VicColor effect: {}", normalized, exception);
            return false;
        }
    }

    private ReloadStats reloadChangedEffectsOnWorker() {
        List<String> scanned = ScriptEffectPaths.scanEffectIds();
        Set<String> currentIds = new HashSet<>();
        for (String id : scanned) {
            currentIds.add(ScriptEffectPaths.normalizeId(id));
        }

        int removed = 0;
        synchronized (this) {
            Iterator<Map.Entry<String, LoadedEffect>> iterator = effects.entrySet().iterator();
            while (iterator.hasNext()) {
                String effectId = iterator.next().getKey();
                if (!currentIds.contains(effectId)) {
                    unloadEffectOnWorkerUnsafe(effectId);
                    iterator.remove();
                    removed++;
                }
            }
        }
        if (removed > 0) {
            LOGGER.debug("VicColor Script Engine: removed {} deleted effect(s)", removed);
        }

        int recompiled = 0;
        int unchanged = 0;
        for (String id : currentIds) {
            if (reloadEffectIfChangedOnWorker(id)) {
                recompiled++;
            } else {
                unchanged++;
            }
        }
        synchronized (this) {
            return new ReloadStats(effects.size(), recompiled, unchanged);
        }
    }

    private boolean reloadEffectIfChangedOnWorker(String normalized) {
        Optional<ScriptEffectPaths.EffectSource> sourceOpt =
                ScriptEffectPaths.resolveEffectSource(normalized);
        if (sourceOpt.isEmpty()) {
            return false;
        }
        ScriptEffectPaths.EffectSource source = sourceOpt.get();
        try {
            synchronized (this) {
                LoadedEffect existing = effects.get(normalized);
                if (existing != null
                        && fileTimesEqual(existing.lastModified(), source.lastModified())) {
                    return false;
                }
            }
            long compileStart = System.nanoTime();
            LoadedEffect compiled = compileEffectOnWorker(normalized, source);
            unloadEffectOnWorkerUnsafe(normalized);
            synchronized (this) {
                if (workerGeneration != generation) return false;
                effects.put(normalized, compiled);
            }
            LOGGER.debug(
                    "VicColor effect '{}' recompiled ({} ms)",
                    normalized,
                    (System.nanoTime() - compileStart) / 1_000_000L);
            return true;
        } catch (RuntimeException exception) {
            LOGGER.error("Failed to reload VicColor effect: {}", normalized, exception);
            return false;
        }
    }

    private LoadedEffect compileEffectOnWorker(String id, ScriptEffectPaths.EffectSource source) {
        Value emit = loadEffectFn.execute(id, source.source(), id + ".py");
        if (emit == null || !emit.canExecute()) {
            throw new IllegalStateException("Effect '" + id + "' must define emit(ctx)");
        }
        return new LoadedEffect(id, source.path(), source.lastModified(), emit);
    }

    private void unloadEffectOnWorkerUnsafe(String effectId) {
        synchronized (this) {
            effects.remove(effectId);
        }
        if (unloadEffectFn != null) {
            try {
                unloadEffectFn.execute(effectId);
            } catch (Throwable throwable) {
                LOGGER.warn("VicColor Script Engine: unload_effect '{}' failed", effectId, throwable);
            }
        }
    }

    private void clearEffectsOnWorkerUnsafe() {
        synchronized (this) {
            effects.clear();
        }
        if (clearEffectsFn != null) {
            try {
                clearEffectsFn.execute();
            } catch (Throwable throwable) {
                LOGGER.warn("VicColor Script Engine: clear_effects failed", throwable);
            }
        }
    }

    private static boolean fileTimesEqual(FileTime left, FileTime right) {
        return left.toMillis() == right.toMillis();
    }

    private void closeSharedContext() {
        if (sharedContext != null) {
            try {
                sharedContext.close();
            } catch (Throwable ignored) {
                // 关闭失败时忽略
            }
            sharedContext = null;
        }
    }

    private void ensureWorker() {
        if (worker == null) {
            worker =
                    Executors.newSingleThreadExecutor(
                            runnable -> {
                                Thread thread = new Thread(runnable, "viccolor-script-worker");
                                thread.setDaemon(true);
                                return thread;
                            });
        }
    }

    private synchronized void submit(Runnable operation) {
        ensureWorker();
        long token = generation;
        worker.execute(() -> {
            if (generation != token) return;
            workerGeneration = token;
            operation.run();
        });
    }

    private synchronized boolean publish(ScriptEngineState next, String reason) {
        if (generation != workerGeneration) return false;
        unavailableReason.set(reason);
        state.set(next);
        return true;
    }

    private void callback(long token, Runnable runnable) {
        mainThreadScheduler.accept(() -> {
            if (generation == token) runnable.run();
        });
    }

    /** 同步热重载（仅供服务端命令触发前的回退路径）。 */
    public void reloadAllEffects() {
        reloadAllEffectsAsync(null);
    }

    public synchronized Optional<FileTime> lastModified(String id) {
        LoadedEffect effect = effects.get(ScriptEffectPaths.normalizeId(id));
        return effect == null ? Optional.empty() : Optional.of(effect.lastModified());
    }

    public synchronized Map<String, String> effectIndex() {
        Map<String, String> index = new LinkedHashMap<>();
        for (LoadedEffect effect : effects.values()) {
            index.put(effect.id(), effect.sourcePath().toString());
        }
        return Collections.unmodifiableMap(index);
    }

    private record ReloadStats(int loadedCount, int recompiledCount, int unchangedCount) {}
}
