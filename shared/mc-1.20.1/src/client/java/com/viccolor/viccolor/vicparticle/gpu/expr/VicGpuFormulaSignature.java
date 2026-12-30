// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu.expr;

import com.viccolor.viccolor.vicparticle.VicParticleCompiledFormula;
import java.util.Objects;

/** 7 通道公式签名，用于 Compute 程序缓存键。 */
public final class VicGpuFormulaSignature {

    private final String motionX;
    private final String motionY;
    private final String motionZ;
    private final String colorR;
    private final String colorG;
    private final String colorB;
    private final String colorA;
    private final String scale;

    public VicGpuFormulaSignature(
            VicParticleCompiledFormula motionX,
            VicParticleCompiledFormula motionY,
            VicParticleCompiledFormula motionZ,
            VicParticleCompiledFormula colorR,
            VicParticleCompiledFormula colorG,
            VicParticleCompiledFormula colorB,
            VicParticleCompiledFormula colorA,
            VicParticleCompiledFormula scale) {
        this.motionX = channelKey(motionX, false);
        this.motionY = channelKey(motionY, false);
        this.motionZ = channelKey(motionZ, false);
        this.colorR = channelKey(colorR, true);
        this.colorG = channelKey(colorG, true);
        this.colorB = channelKey(colorB, true);
        this.colorA = channelKey(colorA, true);
        this.scale = channelKey(scale, true);
    }

    private static String channelKey(VicParticleCompiledFormula formula, boolean colorChannel) {
        if (formula.isLiteralOnlyChannel()) {
            return "L:" + formula.literalValueForGpu(colorChannel);
        }
        if (formula.gpuSourceRaw() != null) {
            return "E:" + formula.gpuSourceRaw();
        }
        return "E:?";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof VicGpuFormulaSignature)) {
            return false;
        }
        VicGpuFormulaSignature that = (VicGpuFormulaSignature) o;
        return Objects.equals(motionX, that.motionX)
                && Objects.equals(motionY, that.motionY)
                && Objects.equals(motionZ, that.motionZ)
                && Objects.equals(colorR, that.colorR)
                && Objects.equals(colorG, that.colorG)
                && Objects.equals(colorB, that.colorB)
                && Objects.equals(colorA, that.colorA)
                && Objects.equals(scale, that.scale);
    }

    @Override
    public int hashCode() {
        return Objects.hash(motionX, motionY, motionZ, colorR, colorG, colorB, colorA, scale);
    }
}
