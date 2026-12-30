// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.viccolor.viccolor.vicparticle.gpu.VicGpuParticleInstance;

/** 将 Script Engine {@link VicParticle} 状态同步到 GPU 渲染实例。 */
final class ScriptParticleBridge {

    private ScriptParticleBridge() {}

    static void syncSpawnToGpu(VicParticle particle, VicGpuParticleInstance gpu, float baseQuadSize) {
        gpu.scriptSimulated = true;
        gpu.snapWorldPosition(particle.x, particle.y, particle.z);
        gpu.applyColor(particle.r, particle.g, particle.b, particle.a);
        gpu.quadSize = Math.max(0.001f, baseQuadSize * particle.size);
        gpu.age = particle.age;
        gpu.lifetime = particle.lifetime;
    }

    static void syncToGpu(VicParticle particle, VicGpuParticleInstance gpu, float baseQuadSize) {
        gpu.scriptSimulated = true;
        gpu.setWorldPosition(particle.x, particle.y, particle.z);
        gpu.applyColor(particle.r, particle.g, particle.b, particle.a);
        gpu.quadSize = Math.max(0.001f, baseQuadSize * particle.size);
        gpu.age = particle.age;
        if (!particle.alive) {
            gpu.remove();
        }
    }
}
