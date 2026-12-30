// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.viccolor.viccolor.vicparticle.ShapeParticle;
import com.viccolor.viccolor.vicparticle.ShapeParticleGroup;
import com.viccolor.viccolor.vicparticle.SingleParticle;
import com.viccolor.viccolor.vicparticle.ModelParticle;
import com.viccolor.viccolor.vicparticle.ModelParticleGroup;
import com.viccolor.viccolor.vicparticle.TextParticle;
import com.viccolor.viccolor.vicparticle.TextParticleGroup;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import java.util.ArrayDeque;
import java.util.ArrayList;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * 粒子对象池：按类型分池复用，避免 tick/生成阶段的频繁分配与 GC。
 * 仅在客户端主线程归还；工作线程 tick 期间只读已有实例字段。
 */
public final class VicParticleObjectPools {

    private static final int GPU_POOL_CAP = 512_000;
    private static final int SHAPE_POOL_CAP = 512_000;
    private static final int TEXT_POOL_CAP = 256_000;
    private static final int MODEL_POOL_CAP = 256_000;
    private static final int SINGLE_POOL_CAP = 65_536;
    private static final int GROUP_LIST_CAP = 256;

    private static final ArrayDeque<VicGpuParticleInstance> gpuFree = new ArrayDeque<>();
    private static final ArrayDeque<ShapeParticle> shapeFree = new ArrayDeque<>();
    private static final ArrayDeque<TextParticle> textFree = new ArrayDeque<>();
    private static final ArrayDeque<ModelParticle> modelFree = new ArrayDeque<>();
    private static final ArrayDeque<SingleParticle> singleFree = new ArrayDeque<>();
    private static final ArrayDeque<ArrayList<ShapeParticle>> shapeGroupLists = new ArrayDeque<>();
    private static final ArrayDeque<ArrayList<TextParticle>> textGroupLists = new ArrayDeque<>();
    private static final ArrayDeque<ArrayList<ModelParticle>> modelGroupLists = new ArrayDeque<>();

    private VicParticleObjectPools() {}

    public static VicGpuParticleInstance obtainGpu(SimpleParticleType particleType, int maxAge) {
        VicGpuParticleInstance instance = gpuFree.pollFirst();
        if (instance == null) {
            instance = VicGpuParticleInstance.allocateEmpty(particleType);
        }
        instance.reinit(particleType, maxAge);
        return instance;
    }

    public static void releaseGpu(VicGpuParticleInstance instance) {
        if (instance == null) {
            return;
        }
        instance.resetForPool();
        if (gpuFree.size() < GPU_POOL_CAP) {
            gpuFree.addLast(instance);
        }
    }

    public static ShapeParticle obtainShape(
            SimpleParticleType particleType, int sampleIndex, double tSample, double pathProgress) {
        ShapeParticle particle = shapeFree.pollFirst();
        if (particle == null) {
            particle = new ShapeParticle(particleType);
        }
        particle.reinit(particleType, sampleIndex, tSample, pathProgress);
        return particle;
    }

    public static void releaseShape(ShapeParticle particle) {
        if (particle == null) {
            return;
        }
        particle.instance.resetForPool();
        if (shapeFree.size() < SHAPE_POOL_CAP) {
            shapeFree.addLast(particle);
        }
    }

    public static TextParticle obtainText(
            SimpleParticleType particleType,
            double localX,
            double localY,
            double localZ,
            int sampleIndex,
            double tSample,
            double pathProgress) {
        TextParticle particle = textFree.pollFirst();
        if (particle == null) {
            particle = new TextParticle(particleType);
        }
        particle.reinit(particleType, localX, localY, localZ, sampleIndex, tSample, pathProgress);
        return particle;
    }

    public static void releaseText(TextParticle particle) {
        if (particle == null) {
            return;
        }
        particle.instance.resetForPool();
        if (textFree.size() < TEXT_POOL_CAP) {
            textFree.addLast(particle);
        }
    }

    public static ModelParticle obtainModel(
            SimpleParticleType particleType,
            double localX,
            double localY,
            double localZ,
            int sampleIndex,
            double tSample,
            double pathProgress,
            float vertexR,
            float vertexG,
            float vertexB,
            float vertexA) {
        ModelParticle particle = modelFree.pollFirst();
        if (particle == null) {
            particle = new ModelParticle(particleType);
        }
        particle.reinit(
                particleType,
                localX,
                localY,
                localZ,
                sampleIndex,
                tSample,
                pathProgress,
                vertexR,
                vertexG,
                vertexB,
                vertexA);
        return particle;
    }

    public static void releaseModel(ModelParticle particle) {
        if (particle == null) {
            return;
        }
        particle.instance.resetForPool();
        if (modelFree.size() < MODEL_POOL_CAP) {
            modelFree.addLast(particle);
        }
    }

    public static SingleParticle obtainSingle() {
        SingleParticle particle = singleFree.pollFirst();
        if (particle == null) {
            particle = new SingleParticle();
        }
        return particle;
    }

    public static void releaseSingle(SingleParticle particle) {
        if (particle == null) {
            return;
        }
        particle.releaseGpuSim();
        particle.instance().resetForPool();
        if (singleFree.size() < SINGLE_POOL_CAP) {
            singleFree.addLast(particle);
        }
    }

    public static ArrayList<ShapeParticle> obtainShapeGroupList(int capacityHint) {
        ArrayList<ShapeParticle> list = shapeGroupLists.pollFirst();
        if (list == null) {
            list = new ArrayList<>(Math.max(16, capacityHint));
        } else {
            list.clear();
            if (list.size() < capacityHint) {
                list.ensureCapacity(capacityHint);
            }
        }
        return list;
    }

    public static void releaseShapeGroupList(ArrayList<ShapeParticle> list) {
        if (list == null) {
            return;
        }
        for (int i = 0, n = list.size(); i < n; i++) {
            releaseShape(list.get(i));
        }
        list.clear();
        if (shapeGroupLists.size() < GROUP_LIST_CAP) {
            shapeGroupLists.addLast(list);
        }
    }

    public static ArrayList<TextParticle> obtainTextGroupList(int capacityHint) {
        ArrayList<TextParticle> list = textGroupLists.pollFirst();
        if (list == null) {
            list = new ArrayList<>(Math.max(16, capacityHint));
        } else {
            list.clear();
            if (list.size() < capacityHint) {
                list.ensureCapacity(capacityHint);
            }
        }
        return list;
    }

    public static void releaseTextGroupList(ArrayList<TextParticle> list) {
        if (list == null) {
            return;
        }
        for (int i = 0, n = list.size(); i < n; i++) {
            releaseText(list.get(i));
        }
        list.clear();
        if (textGroupLists.size() < GROUP_LIST_CAP) {
            textGroupLists.addLast(list);
        }
    }

    public static void releaseShapeGroup(ShapeParticleGroup group) {
        if (group == null) {
            return;
        }
        group.releaseToPool();
    }

    public static void releaseTextGroup(TextParticleGroup group) {
        if (group == null) {
            return;
        }
        group.releaseToPool();
    }

    public static ArrayList<ModelParticle> obtainModelGroupList(int capacityHint) {
        ArrayList<ModelParticle> list = modelGroupLists.pollFirst();
        if (list == null) {
            list = new ArrayList<>(Math.max(16, capacityHint));
        } else {
            list.clear();
            if (list.size() < capacityHint) {
                list.ensureCapacity(capacityHint);
            }
        }
        return list;
    }

    public static void releaseModelGroupList(ArrayList<ModelParticle> list) {
        if (list == null) {
            return;
        }
        for (int i = 0, n = list.size(); i < n; i++) {
            releaseModel(list.get(i));
        }
        list.clear();
        if (modelGroupLists.size() < GROUP_LIST_CAP) {
            modelGroupLists.addLast(list);
        }
    }

    public static void releaseModelGroup(ModelParticleGroup group) {
        if (group == null) {
            return;
        }
        group.releaseToPool();
    }

    /** 世界卸载 / 退出：清空全部池与活跃粒子。 */
    public static void clearAllPools() {
        gpuFree.clear();
        shapeFree.clear();
        textFree.clear();
        modelFree.clear();
        singleFree.clear();
        shapeGroupLists.clear();
        textGroupLists.clear();
        modelGroupLists.clear();
    }
}
