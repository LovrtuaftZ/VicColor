// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.util.HashMap;
import java.util.Map;

/** Refresh 点云存储：与 Simulated {@link ParticleRuntime} 分离。 */
public final class RefreshParticleStore {

    private static final RefreshParticleStore INSTANCE = new RefreshParticleStore();

    private final Map<Long, RefreshPointCloud> clouds = new HashMap<>();

    private RefreshParticleStore() {}

    public static RefreshParticleStore getInstance() {
        return INSTANCE;
    }

    public int liveCount() {
        int count = 0;
        for (RefreshPointCloud cloud : clouds.values()) {
            count += cloud.activeCount();
        }
        return count;
    }

    public int cloudCount() {
        return clouds.size();
    }

    public Iterable<RefreshPointCloud> clouds() {
        return clouds.values();
    }

    public RefreshPointCloud getOrCreate(long emitterId) {
        return clouds.computeIfAbsent(emitterId, RefreshPointCloud::new);
    }

    public boolean hasTemplate(long emitterId) {
        RefreshPointCloud cloud = clouds.get(emitterId);
        return cloud != null && cloud.hasTemplate();
    }

    public void captureTemplate(
            long emitterId,
            double originX,
            double originY,
            double originZ,
            java.util.List<ParticleSpawnCommand> commands,
            double spinYRadPerSec,
            double captureAngleY) {
        RefreshPointCloud cloud = getOrCreate(emitterId);
        cloud.captureTemplate(commands, spinYRadPerSec, captureAngleY);
        cloud.applyTemplateFrame(originX, originY, originZ, captureAngleY);
    }

    public void applyTemplateFrame(
            long emitterId,
            double originX,
            double originY,
            double originZ,
            double wallSeconds) {
        RefreshPointCloud cloud = clouds.get(emitterId);
        if (cloud == null || !cloud.hasTemplate()) {
            return;
        }
        double angleY = wallSeconds * cloud.spinYRadPerSec();
        cloud.applyTemplateFrame(originX, originY, originZ, angleY);
    }

    public void remove(long emitterId) {
        RefreshPointCloud cloud = clouds.remove(emitterId);
        if (cloud != null) {
            cloud.release();
        }
    }

    public void clear() {
        for (RefreshPointCloud cloud : clouds.values()) {
            cloud.release();
        }
        clouds.clear();
    }

    public void shrinkGpuAfterClear() {
        for (RefreshPointCloud cloud : clouds.values()) {
            cloud.shrinkGpuAfterClear();
        }
    }

    public boolean hasPeakGpuBuffers() {
        for (RefreshPointCloud cloud : clouds.values()) {
            if (cloud.estimatedGpuVramBytes() > 0L) {
                return true;
            }
        }
        return false;
    }

    public long estimatedGpuVramBytes() {
        long bytes = 0L;
        for (RefreshPointCloud cloud : clouds.values()) {
            bytes += cloud.estimatedGpuVramBytes();
        }
        return bytes;
    }

    /** P5-2：LOD FROZEN 发射器的 Refresh GPU 模板可丢弃，靠近后 {@link RefreshPointCloud#ensureGpuTemplateUploaded()} 重建。 */
    public int evictFrozenGpuTemplates() {
        int evicted = 0;
        for (RefreshPointCloud cloud : clouds.values()) {
            if (cloud.evictGpuTemplateIfFrozen()) {
                evicted++;
            }
        }
        return evicted;
    }
}
