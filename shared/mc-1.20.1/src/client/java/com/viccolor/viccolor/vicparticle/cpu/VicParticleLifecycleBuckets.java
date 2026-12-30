// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import java.util.ArrayList;
import java.util.function.Consumer;

/**
 * 活跃粒子分桶列表：并行 tick 时仅标记死亡，主线程统一压实并回收到对象池，避免 tick 中 removeIf 与迭代器分配。
 */
public final class VicParticleLifecycleBuckets<T> {

    private final ArrayList<T> active = new ArrayList<>();
    private boolean[] deadFlags = new boolean[0];

    public ArrayList<T> activeView() {
        return active;
    }

    public int size() {
        return active.size();
    }

    public T get(int index) {
        return active.get(index);
    }

    public void add(T value) {
        active.add(value);
    }

    public void clear(Consumer<T> recycler) {
        if (recycler != null) {
            for (int i = 0, n = active.size(); i < n; i++) {
                recycler.accept(active.get(i));
            }
        }
        active.clear();
    }

    /** 并行 tick 前扩容死亡标记数组（仅主线程调用）。 */
    public void prepareDeadFlags() {
        int n = active.size();
        if (deadFlags.length < n) {
            deadFlags = new boolean[Math.max(n, deadFlags.length + (deadFlags.length >> 1) + 16)];
        }
        if (n > 0) {
            java.util.Arrays.fill(deadFlags, 0, n, false);
        }
    }

    public void markDead(int index) {
        deadFlags[index] = true;
    }

    /**
     * 压实活跃列表并将死亡对象交给 recycler（仅主线程）。
     *
     * @return 压实后仍存活的元素数量
     */
    public int compact(Consumer<T> recycler) {
        int write = 0;
        int n = active.size();
        for (int read = 0; read < n; read++) {
            T value = active.get(read);
            if (deadFlags[read]) {
                if (recycler != null) {
                    recycler.accept(value);
                }
            } else {
                if (write != read) {
                    active.set(write, value);
                }
                write++;
            }
        }
        for (int i = write; i < n; i++) {
            active.remove(active.size() - 1);
        }
        return write;
    }
}
