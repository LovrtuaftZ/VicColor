// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL11;

/** Instanced 着色器共用的 Iris / 雾 / 颜色 uniform。 */
final class VicGpuInstancedUniforms {

    private VicGpuInstancedUniforms() {}

    interface Locations {
        int colorModLoc();

        int fogStartLoc();

        int fogEndLoc();

        int fogColorLoc();

        int irisModeLoc();

        int emissiveStrengthLoc();
    }

    static void applyColorFogAndIris(Locations locations) {
        boolean iris = VicGpuShaderPackCompat.isShaderPackInUse();
        if (locations.irisModeLoc() >= 0) {
            GL20.glUniform1i(locations.irisModeLoc(), iris ? 1 : 0);
        }
        if (locations.emissiveStrengthLoc() >= 0) {
            GL20.glUniform1f(
                    locations.emissiveStrengthLoc(),
                    iris ? VicGpuComputeConfig.irisEmissiveStrength() : 1.0f);
        }
        if (locations.colorModLoc() >= 0) {
            float[] color = VicGpuGlCompat.shaderColor();
            GL20.glUniform4f(
                    locations.colorModLoc(), color[0], color[1], color[2], color[3]);
        }
        if (!iris) {
            if (locations.fogStartLoc() >= 0) {
                GL20.glUniform1f(locations.fogStartLoc(), VicGpuGlCompat.shaderFogStart());
            }
            if (locations.fogEndLoc() >= 0) {
                GL20.glUniform1f(locations.fogEndLoc(), VicGpuGlCompat.shaderFogEnd());
            }
            if (locations.fogColorLoc() >= 0) {
                float[] fog = VicGpuGlCompat.shaderFogColor();
                GL20.glUniform4f(locations.fogColorLoc(), fog[0], fog[1], fog[2], fog[3]);
            }
        } else {
            if (locations.fogStartLoc() >= 0) {
                GL20.glUniform1f(locations.fogStartLoc(), Float.MAX_VALUE);
            }
            if (locations.fogEndLoc() >= 0) {
                GL20.glUniform1f(locations.fogEndLoc(), Float.MAX_VALUE);
            }
        }
    }

    /** Iris 半透明 FBO 需分离 Alpha 混合，避免污染 FBO Alpha 通道（参考 Nebula）。 */
    static void applyIrisBlendFunc() {
        VicGpuGlCompat.applyIrisBlendFunc();
    }
}
