// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.viccolor.viccolor.vicparticle.cpu.VicParticleObjectPools;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;
import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleSpriteRegistry;
import com.viccolor.viccolor.vicparticle.gpu.VicRenderFrameGuard;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;

/** Simulated Script 粒子运行时（Refresh 见 {@link RefreshParticleStore}）。 */
public final class ParticleRuntime {

    private static final int MAX_PARTICLES = 65536;
    private static final ParticleRuntime INSTANCE = new ParticleRuntime();

    private final List<ScriptParticleEntry> particles = new ArrayList<>();

    private ParticleRuntime() {}

    public static ParticleRuntime getInstance() {
        return INSTANCE;
    }

    public List<ScriptParticleEntry> view() {
        return Collections.unmodifiableList(particles);
    }

    public int liveCount() {
        return particles.size();
    }

    public boolean hasSimulatedParticles() {
        return !particles.isEmpty();
    }

    public void spawnFromEmitter(
            long emitterId,
            SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            List<ParticleSpawnCommand> commands,
            boolean replaceExisting) {
        if (commands.isEmpty()) {
            return;
        }
        if (replaceExisting) {
            removeForEmitter(emitterId);
        }
        Minecraft mc = Minecraft.getInstance();
        float baseQuadSize = VicGpuParticleSpriteRegistry.baseQuadSize(mc, particleType);
        for (ParticleSpawnCommand command : commands) {
            ensureCapacity();
            VicParticle particle = new VicParticle();
            particle.x = originX + command.localX;
            particle.y = originY + command.localY;
            particle.z = originZ + command.localZ;
            particle.vx = command.vx;
            particle.vy = command.vy;
            particle.vz = command.vz;
            particle.r = command.r;
            particle.g = command.g;
            particle.b = command.b;
            particle.a = command.a;
            particle.size = command.size;
            particle.lifetime = command.lifetime;
            particle.age = 0;

            VicGpuParticleInstance gpu =
                    VicParticleObjectPools.obtainGpu(particleType, particle.lifetime);
            ScriptParticleBridge.syncSpawnToGpu(particle, gpu, baseQuadSize);
            particles.add(new ScriptParticleEntry(emitterId, particle, gpu, baseQuadSize));
        }
    }

    private void removeForEmitter(long emitterId) {
        Iterator<ScriptParticleEntry> iterator = particles.iterator();
        while (iterator.hasNext()) {
            ScriptParticleEntry entry = iterator.next();
            if (entry.emitterId() == emitterId) {
                VicParticleObjectPools.releaseGpu(entry.gpu());
                iterator.remove();
            }
        }
    }

    public void tickAll() {
        Iterator<ScriptParticleEntry> iterator = particles.iterator();
        while (iterator.hasNext()) {
            ScriptParticleEntry entry = iterator.next();
            if (!com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate.shouldSimulateEmitter(
                    entry.emitterId())) {
                continue;
            }
            entry.particle().tick(ScriptSimSettings.velocityScaleForCurrentHz());
            if (!entry.particle().alive) {
                VicParticleObjectPools.releaseGpu(entry.gpu());
                iterator.remove();
                continue;
            }
            ScriptParticleBridge.syncToGpu(entry.particle(), entry.gpu(), entry.baseQuadSize());
        }
    }

    public void clear() {
        for (ScriptParticleEntry entry : particles) {
            VicParticleObjectPools.releaseGpu(entry.gpu());
        }
        particles.clear();
        RefreshParticleStore.getInstance().clear();
        VicRenderFrameGuard.reset();
    }

    public void removeEmitter(long emitterId) {
        removeForEmitter(emitterId);
    }

    public void collectVisibleGpuInstances(Consumer<VicGpuParticleInstance> consumer) {
        for (ScriptParticleEntry entry : particles) {
            if (!com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate.shouldDrawEmitter(
                    entry.emitterId())) {
                continue;
            }
            VicGpuParticleInstance gpu = entry.gpu();
            if (!gpu.isAlive()) {
                continue;
            }
            if (com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig.enableWorkerRenderPack()
                    && com.viccolor.viccolor.vicparticle.gpu.VicParticleRenderPack.isCpuBillboard(gpu)
                    && !gpu.scriptSimulated) {
                continue;
            }
            consumer.accept(gpu);
        }
    }

    public void collectCpuBillboardInstances(
            java.util.Map<net.minecraft.core.particles.SimpleParticleType, java.util.List<VicGpuParticleInstance>>
                    grouped) {
        for (ScriptParticleEntry entry : particles) {
            if (!com.viccolor.viccolor.vicparticle.gpu.VicEffectLodGate.shouldDrawEmitter(
                    entry.emitterId())) {
                continue;
            }
            com.viccolor.viccolor.vicparticle.gpu.VicParticleRenderPack.addCpuBillboard(
                    grouped, entry.gpu());
        }
    }

    private void ensureCapacity() {
        while (particles.size() >= MAX_PARTICLES) {
            ScriptParticleEntry oldest = particles.remove(0);
            VicParticleObjectPools.releaseGpu(oldest.gpu());
        }
    }

    public static final class ScriptParticleEntry {
        private final long emitterId;
        private final VicParticle particle;
        private final VicGpuParticleInstance gpu;
        private final float baseQuadSize;

        ScriptParticleEntry(
                long emitterId, VicParticle particle, VicGpuParticleInstance gpu, float baseQuadSize) {
            this.emitterId = emitterId;
            this.particle = particle;
            this.gpu = gpu;
            this.baseQuadSize = baseQuadSize;
        }

        public long emitterId() {
            return emitterId;
        }

        public VicParticle particle() {
            return particle;
        }

        public VicGpuParticleInstance gpu() {
            return gpu;
        }

        public float baseQuadSize() {
            return baseQuadSize;
        }
    }
}
