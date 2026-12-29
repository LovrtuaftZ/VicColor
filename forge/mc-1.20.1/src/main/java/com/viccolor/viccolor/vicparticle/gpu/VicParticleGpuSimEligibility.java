package com.viccolor.viccolor.vicparticle.gpu;

import com.viccolor.viccolor.vicparticle.VicParticleCompiledFormula;
import com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuSingleGpuProfile;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 判断单粒子是否可走 GPU Compute，并解析字面量 / 表达式编译程序。
 */
@OnlyIn(Dist.CLIENT)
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
        if (!VicGpuComputePipeline.isRuntimeEnabled()) {
            return Optional.empty();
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

    /** @deprecated 使用 {@link #resolveProfile} */
    @Deprecated
    public static boolean isEligible(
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
                        exprParticleScale)
                .isPresent();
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
