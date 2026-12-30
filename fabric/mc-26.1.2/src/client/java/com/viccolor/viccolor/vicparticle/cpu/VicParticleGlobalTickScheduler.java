// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.viccolor.viccolor.vicparticle.ModelParticleGroup;
import com.viccolor.viccolor.vicparticle.ShapeParticleGroup;
import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.TextParticleGroup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuTickExecutor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** 将同一刻的单粒子、形状、文字和模型分成连续区间。每组仅持有一个区间。 */
public final class VicParticleGlobalTickScheduler {
    private VicParticleGlobalTickScheduler() {}

    private record Range(int start, int end, VicParticleTickGroup group) {}

    private static final class Frame {
        private final VicParticleLifecycleBuckets<SingleParticle> singles;
        private final int singleCount;
        private final List<Range> ranges = new ArrayList<>();
        private int count;

        Frame(VicParticleLifecycleBuckets<SingleParticle> singles) {
            this.singles = singles;
            if (singles != null) singles.prepareDeadFlags();
            count = singleCount = singles == null ? 0 : singles.size();
        }

        void prepare(List<? extends VicParticleTickGroup> groups) {
            for (var it = groups.iterator(); it.hasNext(); ) {
                var group = it.next();
                if (group.beginGroupTick()) {
                    int start = count;
                    count += group.liveParticleCount();
                    ranges.add(new Range(start, count, group));
                } else if (group.isEmptyGroup()) {
                    group.releaseToPool();
                    it.remove();
                }
            }
        }

        void update() {
            if (count < VicParticleCpuConfig.minParallelThreshold()) {
                updateRange(0, count);
            } else {
                var pool = VicGpuTickExecutor.executor();
                int parts = Math.min(count, pool.getParallelism() * 4);
                pool.submit(() -> IntStream.range(0, parts).parallel().forEach(i ->
                        updateRange((int) ((long) i * count / parts),
                                (int) ((long) (i + 1) * count / parts)))).join();
            }
        }

        private void updateRange(int start, int end) {
            int i = start;
            for (; i < Math.min(singleCount, end); i++) {
                if (!singles.get(i).tick()) singles.markDead(i);
            }
            if (i >= end) return;

            // 每个区间只定位一次。已准备好的组在 join 之前不会改变长度。
            int lo = 0, hi = ranges.size() - 1;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (i < ranges.get(mid).end()) hi = mid;
                else lo = mid + 1;
            }
            while (i < end) {
                Range range = ranges.get(lo++);
                int stop = Math.min(range.end(), end);
                for (; i < stop; i++) range.group().tickGroupParticle(i - range.start());
            }
        }

        void tickGroups(List<ShapeParticleGroup> shapes, List<TextParticleGroup> texts,
                List<ModelParticleGroup> models) {
            prepare(shapes);
            prepare(texts);
            prepare(models);
            update();

            boolean expired = false;
            for (Range range : ranges) {
                if (!range.group().endGroupTick()) expired = true;
            }
            if (expired) {
                shapes.removeIf(ShapeParticleGroup::isEmptyGroup);
                texts.removeIf(TextParticleGroup::isEmptyGroup);
                models.removeIf(ModelParticleGroup::isEmptyGroup);
            }
        }
    }

    public static void tickSingles(
            VicParticleLifecycleBuckets<SingleParticle> singles,
            Consumer<SingleParticle> recycler) {
        singles.prepareDeadFlags();
        int singleCount = singles.size();
        if (singleCount == 0) {
            return;
        }

        int threshold = VicParticleCpuConfig.minParallelThreshold();
        if (singleCount < threshold) {
            for (int i = 0; i < singleCount; i++) {
                if (!singles.get(i).tick()) {
                    singles.markDead(i);
                }
            }
        } else {
            VicGpuTickExecutor.parallelForIndices(
                    singleCount,
                    i -> {
                        if (!singles.get(i).tick()) {
                            singles.markDead(i);
                        }
                    });
        }
        singles.compact(recycler);
    }

    public static void tickAllGroups(
            List<ShapeParticleGroup> shapeGroups,
            List<TextParticleGroup> textGroups,
            List<ModelParticleGroup> modelGroups) {
        new Frame(null).tickGroups(shapeGroups, textGroups, modelGroups);
    }

    public static void tickSinglesAndGroups(
            VicParticleLifecycleBuckets<SingleParticle> singles,
            Consumer<SingleParticle> singleRecycler,
            List<ShapeParticleGroup> shapeGroups,
            List<TextParticleGroup> textGroups,
            List<ModelParticleGroup> modelGroups) {
        if (shapeGroups.isEmpty() && textGroups.isEmpty() && modelGroups.isEmpty()) {
            tickSingles(singles, singleRecycler);
            return;
        }
        new Frame(singles).tickGroups(shapeGroups, textGroups, modelGroups);
        singles.compact(singleRecycler);
    }
}
