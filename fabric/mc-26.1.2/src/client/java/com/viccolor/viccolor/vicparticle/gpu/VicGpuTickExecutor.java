// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;



import com.viccolor.viccolor.vicparticle.cpu.VicParticleCpuConfig;

import java.util.List;

import java.util.concurrent.ForkJoinPool;

import java.util.concurrent.TimeUnit;

import java.util.function.IntConsumer;



/** 多线程 tick / 顶点展开线程池（与渲染线程分离，仅做 CPU 并行计算）。 */

public final class VicGpuTickExecutor {



    private static final ForkJoinPool POOL =

            new ForkJoinPool(Math.max(2, Runtime.getRuntime().availableProcessors() - 1));



    private VicGpuTickExecutor() {}



    public static ForkJoinPool executor() {

        return POOL;

    }



    /** 当前生效的并行阈值（来自 {@link VicParticleCpuConfig}）。 */

    public static int parallelThreshold() {

        return VicParticleCpuConfig.minParallelThreshold();

    }



    public static void parallelForIndices(int count, IntConsumer consumer) {

        if (count <= 0) {

            return;

        }

        if (count < parallelThreshold()) {

            for (int i = 0; i < count; i++) {

                consumer.accept(i);

            }

            return;

        }

        POOL.submit(

                        () -> {

                            java.util.stream.IntStream.range(0, count).parallel().forEach(consumer);

                        })

                .join();

    }



    public static <T> void parallelForEach(List<T> items, java.util.function.Consumer<T> consumer) {

        if (items.isEmpty()) {

            return;

        }

        if (items.size() < parallelThreshold()) {

            for (T item : items) {

                consumer.accept(item);

            }

            return;

        }

        POOL.submit(() -> items.parallelStream().forEach(consumer)).join();

    }



    public static void shutdown() {

        POOL.shutdown();

        try {

            if (!POOL.awaitTermination(5, TimeUnit.SECONDS)) {

                POOL.shutdownNow();

            }

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            POOL.shutdownNow();

        }

    }

}


