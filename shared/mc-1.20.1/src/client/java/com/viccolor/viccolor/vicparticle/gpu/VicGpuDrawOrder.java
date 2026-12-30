// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleRenderType;

/** 无光影半透明 billboard 绘制顺序（远 → 近，与原版 ParticleEngine 一致）。 */
final class VicGpuDrawOrder {

    private VicGpuDrawOrder() {}

    static boolean needsTranslucentSort(ParticleRenderType renderType) {
        if (VicGpuShaderPackCompat.isShaderPackInUse()) {
            return false;
        }
        return renderType == ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT
                || renderType == ParticleRenderType.TERRAIN_SHEET;
    }

    static void sortBackToFront(
            List<VicGpuParticleInstance> instances, Camera camera, float partialTick) {
        if (instances == null || instances.size() < 2) {
            return;
        }
        double cx = camera.getPosition().x;
        double cy = camera.getPosition().y;
        double cz = camera.getPosition().z;
        instances.sort(
                Comparator.comparingDouble(
                                (VicGpuParticleInstance inst) ->
                                        distanceSquared(inst, cx, cy, cz, partialTick))
                        .reversed());
    }

    private static double distanceSquared(
            VicGpuParticleInstance inst,
            double cameraX,
            double cameraY,
            double cameraZ,
            float partialTick) {
        double dx = inst.renderX(partialTick) - cameraX;
        double dy = inst.renderY(partialTick) - cameraY;
        double dz = inst.renderZ(partialTick) - cameraZ;
        return dx * dx + dy * dy + dz * dz;
    }

    /** worker pack 内 8-float 实例：world x,y,z, quadSize, rgba。 */
    static void sortBillboardPackBackToFront(
            float[] worldInstances, int[] packedLights, int count, Camera camera) {
        if (worldInstances == null || count < 2) {
            return;
        }
        double cx = camera.getPosition().x;
        double cy = camera.getPosition().y;
        double cz = camera.getPosition().z;
        Integer[] order = new Integer[count];
        for (int i = 0; i < count; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(
                order,
                (a, b) -> {
                    double da = packDistanceSquared(worldInstances, a, cx, cy, cz);
                    double db = packDistanceSquared(worldInstances, b, cx, cy, cz);
                    return Double.compare(db, da);
                });
        sortBillboardPackInPlace(worldInstances, packedLights, count, order);
    }

    private static double packDistanceSquared(
            float[] worldInstances, int index, double cx, double cy, double cz) {
        int base = index * 8;
        double dx = worldInstances[base] - cx;
        double dy = worldInstances[base + 1] - cy;
        double dz = worldInstances[base + 2] - cz;
        return dx * dx + dy * dy + dz * dz;
    }

    private static void sortBillboardPackInPlace(
            float[] worldInstances, int[] packedLights, int count, Integer[] order) {
        float[] worldScratch = new float[count * 8];
        int[] lightScratch = new int[count];
        for (int dst = 0; dst < count; dst++) {
            int src = order[dst];
            System.arraycopy(worldInstances, src * 8, worldScratch, dst * 8, 8);
            lightScratch[dst] = packedLights[src];
        }
        System.arraycopy(worldScratch, 0, worldInstances, 0, worldScratch.length);
        System.arraycopy(lightScratch, 0, packedLights, 0, count);
    }
}
