// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate;
import com.viccolor.viccolor.vicparticle.gpu.VicEffectLodTier;
import com.viccolor.viccolor.vicparticle.gpu.VicRefreshDecimation;
import com.viccolor.viccolor.vicparticle.gpu.VicRefreshPointCloudGpu;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import java.util.List;

/**
 * Refresh 点云 SoA：模板 + 帧态世界坐标，无 {@link VicGpuParticleInstance} 对象开销。
 */
public final class RefreshPointCloud {

    private final long emitterId;
    private int activeCount;

    private double[] baseLocalX;
    private double[] baseLocalY;
    private double[] baseLocalZ;
    private float[] colorsR;
    private float[] colorsG;
    private float[] colorsB;
    private float[] colorsA;
    private float[] sizeScales;

    private float[] worldX;
    private float[] worldY;
    private float[] worldZ;

    private double spinYRadPerSec;
    private boolean templateReady;
    private final VicRefreshPointCloudGpu gpu = new VicRefreshPointCloudGpu();

    RefreshPointCloud(long emitterId) {
        this.emitterId = emitterId;
    }

    public long emitterId() {
        return emitterId;
    }

    public int activeCount() {
        return activeCount;
    }

    public int decimatedCount(int stride) {
        return VicRefreshDecimation.decimatedCount(activeCount, stride);
    }

    boolean hasTemplate() {
        return templateReady;
    }

    public double spinYRadPerSec() {
        return spinYRadPerSec;
    }

    void captureTemplate(
            List<ParticleSpawnCommand> commands, double spinYRadPerSec, double captureAngleY) {
        if (commands.isEmpty()) {
            return;
        }
        this.spinYRadPerSec = spinYRadPerSec;
        int count = commands.size();
        ensureArrays(count);
        activeCount = count;

        double cosInv = Math.cos(-captureAngleY);
        double sinInv = Math.sin(-captureAngleY);

        for (int index = 0; index < count; index++) {
            ParticleSpawnCommand command = commands.get(index);
            double lx = command.localX;
            double ly = command.localY;
            double lz = command.localZ;

            if (spinYRadPerSec != 0.0) {
                baseLocalX[index] = lx * cosInv - lz * sinInv;
                baseLocalZ[index] = lx * sinInv + lz * cosInv;
            } else {
                baseLocalX[index] = lx;
                baseLocalZ[index] = lz;
            }
            baseLocalY[index] = ly;
            colorsR[index] = command.r;
            colorsG[index] = command.g;
            colorsB[index] = command.b;
            colorsA[index] = command.a;
            sizeScales[index] = command.size;
        }

        templateReady = true;
        if (VicGpuComputeConfig.enableRefreshGpuTransform()) {
            gpu.uploadTemplate(
                    count,
                    baseLocalX,
                    baseLocalY,
                    baseLocalZ,
                    colorsR,
                    colorsG,
                    colorsB,
                    colorsA,
                    sizeScales);
        }
        if (!VicGpuComputeConfig.enableRefreshGpuTransform()) {
            applyTemplateFrame(0, 0, 0, captureAngleY);
        }
    }

    public boolean isGpuTemplateReady() {
        return gpu.isReady();
    }

    public int gpuPointCount() {
        return gpu.pointCount();
    }

    public int gpuTemplateSsbo() {
        return gpu.templateSsbo();
    }

    public void ensureGpuTemplateUploaded() {
        if (VicGpuComputeConfig.enableRefreshGpuTransform() && templateReady && !gpu.isReady()) {
            gpu.uploadTemplate(
                    activeCount,
                    baseLocalX,
                    baseLocalY,
                    baseLocalZ,
                    colorsR,
                    colorsG,
                    colorsB,
                    colorsA,
                    sizeScales);
        }
    }

    void applyTemplateFrame(double originX, double originY, double originZ, double angleY) {
        if (!templateReady || activeCount == 0) {
            return;
        }

        double cos = Math.cos(angleY);
        double sin = Math.sin(angleY);

        for (int index = 0; index < activeCount; index++) {
            double lx = baseLocalX[index];
            double ly = baseLocalY[index];
            double lz = baseLocalZ[index];

            double xRot = lx * cos - lz * sin;
            double zRot = lx * sin + lz * cos;

            worldX[index] = (float) (originX + xRot);
            worldY[index] = (float) (originY + ly);
            worldZ[index] = (float) (originZ + zRot);
        }
    }

    /** 将可见点写入 scratch（相机相对坐标）。 */
    public int packPoints(float[] scratch, int offset, double camX, double camY, double camZ) {
        return packPoints(scratch, offset, camX, camY, camZ, 1);
    }

    public int packPoints(
            float[] scratch, int offset, double camX, double camY, double camZ, int stride) {
        if (!templateReady || activeCount == 0) {
            return 0;
        }
        int step = Math.max(1, stride);
        int written = 0;
        for (int index = 0; index < activeCount; index += step) {
            if (colorsA[index] <= 0f) {
                continue;
            }
            int base = offset + written * 8;
            scratch[base] = worldX[index] - (float) camX;
            scratch[base + 1] = worldY[index] - (float) camY;
            scratch[base + 2] = worldZ[index] - (float) camZ;
            scratch[base + 3] = colorsR[index];
            scratch[base + 4] = colorsG[index];
            scratch[base + 5] = colorsB[index];
            scratch[base + 6] = colorsA[index];
            scratch[base + 7] = Math.max(0.001f, sizeScales[index]);
            written++;
        }
        return written;
    }

    /** Worker Render Pack：世界坐标打包（渲染时再减相机）。 */
    public int packPointsWorld(float[] scratch, int offset) {
        if (!templateReady || activeCount == 0) {
            return 0;
        }
        int written = 0;
        for (int index = 0; index < activeCount; index++) {
            if (colorsA[index] <= 0f) {
                continue;
            }
            int base = offset + written * 8;
            scratch[base] = worldX[index];
            scratch[base + 1] = worldY[index];
            scratch[base + 2] = worldZ[index];
            scratch[base + 3] = colorsR[index];
            scratch[base + 4] = colorsG[index];
            scratch[base + 5] = colorsB[index];
            scratch[base + 6] = colorsA[index];
            scratch[base + 7] = Math.max(0.001f, sizeScales[index]);
            written++;
        }
        return written;
    }

    void release() {
        activeCount = 0;
        baseLocalX = null;
        baseLocalY = null;
        baseLocalZ = null;
        colorsR = null;
        colorsG = null;
        colorsB = null;
        colorsA = null;
        sizeScales = null;
        worldX = null;
        worldY = null;
        worldZ = null;
        templateReady = false;
        spinYRadPerSec = 0.0;
        gpu.destroy();
    }

    void shrinkGpuAfterClear() {
        gpu.shrinkToInitial();
    }

    long estimatedGpuVramBytes() {
        return gpu.estimatedVramBytes();
    }

    boolean evictGpuTemplateIfFrozen() {
        if (!gpu.isReady()) {
            return false;
        }
        if (VicEffectLodGate.simTierForEmitter(emitterId) != VicEffectLodTier.FROZEN) {
            return false;
        }
        gpu.destroy();
        return true;
    }

    private void ensureArrays(int count) {
        if (baseLocalX != null && baseLocalX.length >= count) {
            return;
        }
        baseLocalX = new double[count];
        baseLocalY = new double[count];
        baseLocalZ = new double[count];
        colorsR = new float[count];
        colorsG = new float[count];
        colorsB = new float[count];
        colorsA = new float[count];
        sizeScales = new float[count];
        worldX = new float[count];
        worldY = new float[count];
        worldZ = new float[count];
    }
}
