// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.mojang.logging.LogUtils;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;

/**
 * 将整帧粒子 tick 投递到独立单线程执行器，ClientTick START 发起、END 同步完成。
 *
 * <p>与 {@link com.viccolor.viccolor.vicparticle.gpu.VicGpuTickExecutor} 的 ForkJoinPool 分离，
 * 避免「异步帧任务占用池线程 + 帧内 parallelForIndices 再向同池 submit」导致的嵌套死锁。
 */
public final class VicParticleAsyncTick {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ExecutorService DISPATCH =
            Executors.newSingleThreadExecutor(
                    r -> {
                        Thread t = new Thread(r, "VicColor-ParticleTick");
                        t.setDaemon(true);
                        return t;
                    });

    private static final AtomicReference<CompletableFuture<Void>> IN_FLIGHT = new AtomicReference<>();
    private static final AtomicReference<Throwable> TICK_FAILURE = new AtomicReference<>();

    private VicParticleAsyncTick() {}

    public static void submit(Runnable tickWork) {
        CompletableFuture<Void> previous = IN_FLIGHT.getAndSet(null);
        if (previous != null) {
            previous.join();
        }
        TICK_FAILURE.set(null);
        IN_FLIGHT.set(
                CompletableFuture.runAsync(
                        () -> {
                            try {
                                tickWork.run();
                            } catch (RuntimeException | Error ex) {
                                TICK_FAILURE.set(ex);
                                LOGGER.error("VicColor particle tick failed", ex);
                            }
                        },
                        DISPATCH));
    }

    /** ClientTick END：在渲染前等待本帧 tick 完成。 */
    public static void awaitFrame() {
        CompletableFuture<Void> future = IN_FLIGHT.getAndSet(null);
        if (future != null) {
            future.join();
        }
        Throwable failure = TICK_FAILURE.getAndSet(null);
        if (failure != null) {
            if (failure instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (failure instanceof Error error) {
                throw error;
            }
            throw new RuntimeException(failure);
        }
    }

    public static void cancelAndAwait() {
        CompletableFuture<Void> future = IN_FLIGHT.getAndSet(null);
        if (future != null) {
            future.join();
        }
        TICK_FAILURE.set(null);
    }

    public static void shutdown() {
        cancelAndAwait();
        DISPATCH.shutdown();
        try {
            if (!DISPATCH.awaitTermination(5, TimeUnit.SECONDS)) {
                DISPATCH.shutdownNow();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            DISPATCH.shutdownNow();
        }
    }
}
