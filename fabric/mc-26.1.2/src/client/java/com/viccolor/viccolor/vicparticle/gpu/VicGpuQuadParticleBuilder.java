// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Quaternionf;

/** 将 VicColor billboard 实例写入原版 {@link QuadParticleRenderState}。 */
public final class VicGpuQuadParticleBuilder {

    private VicGpuQuadParticleBuilder() {}

    public static void addInstance(
            QuadParticleRenderState state,
            VicGpuParticleInstance instance,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            float partialTick) {
        if (instance == null || !instance.isVisible() || state == null || binding == null) {
            return;
        }
        addBillboard(
                state,
                binding,
                camera,
                instance.renderX(partialTick),
                instance.renderY(partialTick),
                instance.renderZ(partialTick),
                instance.quadSize,
                instance.r,
                instance.g,
                instance.b,
                instance.a,
                instance.packedLight);
    }

    public static void addBillboard(
            QuadParticleRenderState state,
            VicGpuParticleSpriteBinding binding,
            Camera camera,
            double worldX,
            double worldY,
            double worldZ,
            float quadSize,
            float r,
            float g,
            float b,
            float a,
            int packedLight) {
        if (state == null || binding == null || a <= 0f) {
            return;
        }
        Quaternionf rotation = camera.rotation();
        int color = ARGB.colorFromFloat(a, r, g, b);
        int light =
                VicGpuShaderPackCompat.isShaderPackInUse()
                        ? LightCoordsUtil.FULL_BRIGHT
                        : packedLight;
        state.add(
                binding.layer(),
                (float) (worldX - VicGpuGlCompat.camX(camera)),
                (float) (worldY - VicGpuGlCompat.camY(camera)),
                (float) (worldZ - VicGpuGlCompat.camZ(camera)),
                rotation.x,
                rotation.y,
                rotation.z,
                rotation.w,
                quadSize,
                binding.u0(),
                binding.u1(),
                binding.v0(),
                binding.v1(),
                color,
                light);
    }
}
