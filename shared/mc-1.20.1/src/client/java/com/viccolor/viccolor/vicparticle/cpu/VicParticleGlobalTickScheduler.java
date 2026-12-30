// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.viccolor.viccolor.vicparticle.ModelParticleGroup;
import com.viccolor.viccolor.vicparticle.ShapeParticleGroup;
import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.TextParticleGroup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuTickExecutor;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * 全局并行 tick：单粒子 + 全部 shape/text/model 组内粒子合并为统一 work 队列。
 */
public final class VicParticleGlobalTickScheduler {

    private VicParticleGlobalTickScheduler() {}

    private static final class GroupTickFrame {
        final ArrayList<GroupParticleTask> particleTasks = new ArrayList<>();
        final ArrayList<ShapeParticleGroup> preparedShapes = new ArrayList<>();
        final ArrayList<TextParticleGroup> preparedTexts = new ArrayList<>();
        final ArrayList<ModelParticleGroup> preparedModels = new ArrayList<>();
    }

    private static final class GroupParticleTask {
        private final ShapeParticleGroup shapeGroup;
        private final TextParticleGroup textGroup;
        private final ModelParticleGroup modelGroup;
        private final int particleIndex;

        GroupParticleTask(ShapeParticleGroup group, int particleIndex) {
            this.shapeGroup = group;
            this.textGroup = null;
            this.modelGroup = null;
            this.particleIndex = particleIndex;
        }

        GroupParticleTask(TextParticleGroup group, int particleIndex) {
            this.shapeGroup = null;
            this.textGroup = group;
            this.modelGroup = null;
            this.particleIndex = particleIndex;
        }

        GroupParticleTask(ModelParticleGroup group, int particleIndex) {
            this.shapeGroup = null;
            this.textGroup = null;
            this.modelGroup = group;
            this.particleIndex = particleIndex;
        }

        void run() {
            if (shapeGroup != null) {
                shapeGroup.tickGroupParticle(particleIndex);
            } else if (textGroup != null) {
                textGroup.tickGroupParticle(particleIndex);
            } else {
                modelGroup.tickGroupParticle(particleIndex);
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
        GroupTickFrame frame = new GroupTickFrame();
        buildGroupParticleTasks(frame, shapeGroups, textGroups, modelGroups);
        int taskCount = frame.particleTasks.size();
        if (taskCount == 0) {
            removeExpiredGroups(shapeGroups, textGroups, modelGroups);
            return;
        }

        int threshold = VicParticleCpuConfig.minParallelThreshold();
        if (taskCount < threshold) {
            runGroupTasksSerial(frame);
        } else {
            VicGpuTickExecutor.parallelForEach(frame.particleTasks, GroupParticleTask::run);
        }

        finishPreparedGroups(frame, shapeGroups, textGroups, modelGroups);
    }

    public static void tickSinglesAndGroups(
            VicParticleLifecycleBuckets<SingleParticle> singles,
            Consumer<SingleParticle> singleRecycler,
            List<ShapeParticleGroup> shapeGroups,
            List<TextParticleGroup> textGroups,
            List<ModelParticleGroup> modelGroups) {
        singles.prepareDeadFlags();
        int singleCount = singles.size();
        GroupTickFrame frame = new GroupTickFrame();
        buildGroupParticleTasks(frame, shapeGroups, textGroups, modelGroups);
        int groupTaskCount = frame.particleTasks.size();
        int totalWork = singleCount + groupTaskCount;
        if (totalWork == 0) {
            singles.compact(singleRecycler);
            removeExpiredGroups(shapeGroups, textGroups, modelGroups);
            return;
        }

        int threshold = VicParticleCpuConfig.minParallelThreshold();
        if (totalWork < threshold) {
            for (int i = 0; i < singleCount; i++) {
                if (!singles.get(i).tick()) {
                    singles.markDead(i);
                }
            }
            runGroupTasksSerial(frame);
        } else {
            final int singlesAtStart = singleCount;
            final ArrayList<GroupParticleTask> groupTasks = frame.particleTasks;
            VicGpuTickExecutor.parallelForIndices(
                    totalWork,
                    workIndex -> {
                        if (workIndex < singlesAtStart) {
                            if (!singles.get(workIndex).tick()) {
                                singles.markDead(workIndex);
                            }
                        } else {
                            groupTasks.get(workIndex - singlesAtStart).run();
                        }
                    });
        }

        singles.compact(singleRecycler);
        finishPreparedGroups(frame, shapeGroups, textGroups, modelGroups);
    }

    private static void buildGroupParticleTasks(
            GroupTickFrame frame,
            List<ShapeParticleGroup> shapeGroups,
            List<TextParticleGroup> textGroups,
            List<ModelParticleGroup> modelGroups) {
        for (int g = 0, shapeGroupCount = shapeGroups.size(); g < shapeGroupCount; g++) {
            ShapeParticleGroup group = shapeGroups.get(g);
            if (!group.beginGroupTick()) {
                continue;
            }
            frame.preparedShapes.add(group);
            int particleCount = group.liveParticleCount();
            for (int i = 0; i < particleCount; i++) {
                frame.particleTasks.add(new GroupParticleTask(group, i));
            }
        }

        for (int g = 0, textGroupCount = textGroups.size(); g < textGroupCount; g++) {
            TextParticleGroup group = textGroups.get(g);
            if (!group.beginGroupTick()) {
                continue;
            }
            frame.preparedTexts.add(group);
            int particleCount = group.liveParticleCount();
            for (int i = 0; i < particleCount; i++) {
                frame.particleTasks.add(new GroupParticleTask(group, i));
            }
        }

        for (int g = 0, modelGroupCount = modelGroups.size(); g < modelGroupCount; g++) {
            ModelParticleGroup group = modelGroups.get(g);
            if (!group.beginGroupTick()) {
                continue;
            }
            frame.preparedModels.add(group);
            int particleCount = group.liveParticleCount();
            for (int i = 0; i < particleCount; i++) {
                frame.particleTasks.add(new GroupParticleTask(group, i));
            }
        }
    }

    private static void runGroupTasksSerial(GroupTickFrame frame) {
        for (int t = 0, n = frame.particleTasks.size(); t < n; t++) {
            frame.particleTasks.get(t).run();
        }
    }

    private static void finishPreparedGroups(
            GroupTickFrame frame,
            List<ShapeParticleGroup> shapeGroups,
            List<TextParticleGroup> textGroups,
            List<ModelParticleGroup> modelGroups) {
        for (int i = 0, n = frame.preparedShapes.size(); i < n; i++) {
            ShapeParticleGroup group = frame.preparedShapes.get(i);
            if (!group.endGroupTick()) {
                shapeGroups.remove(group);
            }
        }
        for (int i = 0, n = frame.preparedTexts.size(); i < n; i++) {
            TextParticleGroup group = frame.preparedTexts.get(i);
            if (!group.endGroupTick()) {
                textGroups.remove(group);
            }
        }
        for (int i = 0, n = frame.preparedModels.size(); i < n; i++) {
            ModelParticleGroup group = frame.preparedModels.get(i);
            if (!group.endGroupTick()) {
                modelGroups.remove(group);
            }
        }
    }

    private static void removeExpiredGroups(
            List<ShapeParticleGroup> shapeGroups,
            List<TextParticleGroup> textGroups,
            List<ModelParticleGroup> modelGroups) {
        for (Iterator<ShapeParticleGroup> it = shapeGroups.iterator(); it.hasNext(); ) {
            ShapeParticleGroup g = it.next();
            if (g.isEmptyGroup()) {
                g.releaseToPool();
                it.remove();
            }
        }
        for (Iterator<TextParticleGroup> it = textGroups.iterator(); it.hasNext(); ) {
            TextParticleGroup g = it.next();
            if (g.isEmptyGroup()) {
                g.releaseToPool();
                it.remove();
            }
        }
        for (Iterator<ModelParticleGroup> it = modelGroups.iterator(); it.hasNext(); ) {
            ModelParticleGroup g = it.next();
            if (g.isEmptyGroup()) {
                g.releaseToPool();
                it.remove();
            }
        }
    }
}
