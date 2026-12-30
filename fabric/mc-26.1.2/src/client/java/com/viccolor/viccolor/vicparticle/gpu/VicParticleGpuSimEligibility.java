// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.vicparticle.VicParticleCompiledFormula;
import com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuSingleGpuProfile;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceProvider;

/**
 * 判断单粒子是否可走 GPU Compute，并解析字面量 / 表达式编译程序。
 */
public final class VicParticleGpuSimEligibility {

    private VicParticleGpuSimEligibility() {}

    public static Optional<VicGpuSingleGpuProfile> resolveProfile(
            VicParticleCompiledFormula exprCurrentX,
            VicParticleCompiledFormula exprCurrentY,
            VicParticleCompiledFormula exprCurrentZ,
            VicParticleCompiledFormula exprColorR,
            VicParticleCompiledFormula exprColorG,
            VicParticleCompiledFormula exprColorB,
            VicParticleCompiledFormula exprColorA,
            VicParticleCompiledFormula exprParticleScale) {
        return resolveProfile(
                exprCurrentX,
                exprCurrentY,
                exprCurrentZ,
                exprColorR,
                exprColorG,
                exprColorB,
                exprColorA,
                exprParticleScale,
                false);
    }

    public static Optional<VicGpuSingleGpuProfile> resolveProfile(
            VicParticleCompiledFormula exprCurrentX,
            VicParticleCompiledFormula exprCurrentY,
            VicParticleCompiledFormula exprCurrentZ,
            VicParticleCompiledFormula exprColorR,
            VicParticleCompiledFormula exprColorG,
            VicParticleCompiledFormula exprColorB,
            VicParticleCompiledFormula exprColorA,
            VicParticleCompiledFormula exprParticleScale,
            boolean motionPresetLiteralGpu) {
        if (!VicGpuComputePipeline.isRuntimeEnabled()) {
            return Optional.empty();
        }
        // 固定运动预设不意味着颜色与尺寸也固定，动态通道仍须编译或回退 CPU。
        if (motionPresetLiteralGpu
                && allLiteralOnly(exprColorR, exprColorG, exprColorB, exprColorA, exprParticleScale)) {
            return Optional.of(
                    new VicGpuSingleGpuProfile(VicGpuSingleGpuProfile.LITERAL_PROGRAM_ID, false));
        }
        if (anyCompileFailed(
                exprCurrentX,
                exprCurrentY,
                exprCurrentZ,
                exprColorR,
                exprColorG,
                exprColorB,
                exprColorA,
                exprParticleScale)) {
            return Optional.empty();
        }

        boolean anyExpression =
                exprCurrentX.hasExpression()
                        || exprCurrentY.hasExpression()
                        || exprCurrentZ.hasExpression()
                        || exprColorR.hasExpression()
                        || exprColorG.hasExpression()
                        || exprColorB.hasExpression()
                        || exprColorA.hasExpression()
                        || exprParticleScale.hasExpression();

        if (!anyExpression) {
            if (allLiteralOnly(
                    exprCurrentX,
                    exprCurrentY,
                    exprCurrentZ,
                    exprColorR,
                    exprColorG,
                    exprColorB,
                    exprColorA,
                    exprParticleScale)) {
                return Optional.of(
                        new VicGpuSingleGpuProfile(VicGpuSingleGpuProfile.LITERAL_PROGRAM_ID, false));
            }
            return Optional.empty();
        }

        if (!VicGpuComputeConfig.enableExprCompile()) {
            return Optional.empty();
        }

        ResourceProvider provider = Minecraft.getInstance().getResourceManager();
        if (provider == null) {
            return Optional.empty();
        }

        int programId =
                VicGpuComputeProgramCache.resolveExprProgramId(
                        provider,
                        exprCurrentX,
                        exprCurrentY,
                        exprCurrentZ,
                        exprColorR,
                        exprColorG,
                        exprColorB,
                        exprColorA,
                        exprParticleScale);
        if (programId < 0) {
            return Optional.empty();
        }
        return Optional.of(new VicGpuSingleGpuProfile(programId, true));
    }

    private static boolean anyCompileFailed(VicParticleCompiledFormula... formulas) {
        for (VicParticleCompiledFormula formula : formulas) {
            if (formula.compileFailed) {
                return true;
            }
        }
        return false;
    }

    private static boolean allLiteralOnly(VicParticleCompiledFormula... formulas) {
        for (VicParticleCompiledFormula formula : formulas) {
            if (!formula.isLiteralOnlyChannel()) {
                return false;
            }
        }
        return true;
    }
}
