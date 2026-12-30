// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.vicparticle.VicParticleCompiledFormula;
import com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuComputeShaderBuilder;
import com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuFormulaSignature;
import com.viccolor.viccolor.vicparticle.gpu.expr.VicGpuSingleGpuProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.slf4j.Logger;

/** 缓存字面量 Compute 与按公式签名编译的动态 Compute 程序。 */
public final class VicGpuComputeProgramCache {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_CACHED_PROGRAMS = 128;

    private static VicGpuBoundComputeProgram literalProgram;
    private static final Map<VicGpuFormulaSignature, Integer> SIGNATURE_TO_ID = new HashMap<>();
    private static final Map<Integer, VicGpuBoundComputeProgram> PROGRAMS = new HashMap<>();
    private static final Set<String> LOGGED_FAILURES = ConcurrentHashMap.newKeySet();
    private static int nextProgramId = 1;

    private VicGpuComputeProgramCache() {}

    public static void initLiteralProgram(ResourceProvider provider) {
        literalProgram = VicGpuBoundComputeProgram.loadLiteral(provider);
        PROGRAMS.put(VicGpuSingleGpuProfile.LITERAL_PROGRAM_ID, literalProgram);
    }

    public static VicGpuBoundComputeProgram program(int programId) {
        return PROGRAMS.get(programId);
    }

    public static int resolveExprProgramId(
            ResourceProvider provider,
            VicParticleCompiledFormula motionX,
            VicParticleCompiledFormula motionY,
            VicParticleCompiledFormula motionZ,
            VicParticleCompiledFormula colorR,
            VicParticleCompiledFormula colorG,
            VicParticleCompiledFormula colorB,
            VicParticleCompiledFormula colorA,
            VicParticleCompiledFormula scale) {
        VicGpuFormulaSignature signature =
                new VicGpuFormulaSignature(motionX, motionY, motionZ, colorR, colorG, colorB, colorA, scale);
        Integer existing = SIGNATURE_TO_ID.get(signature);
        if (existing != null) {
            return existing;
        }
        if (PROGRAMS.size() >= MAX_CACHED_PROGRAMS) {
            logFailureOnce(signature, "GPU compute program cache full");
            return -1;
        }

        VicGpuComputeShaderBuilder.BuildResult built =
                VicGpuComputeShaderBuilder.build(
                        provider, motionX, motionY, motionZ, colorR, colorG, colorB, colorA, scale);
        if (!built.isSuccess()) {
            logFailureOnce(signature, built.failureReason());
            return -1;
        }

        VicGpuBoundComputeProgram program = VicGpuBoundComputeProgram.compileExpr(built.source());
        if (!program.isValid()) {
            logFailureOnce(signature, "OpenGL compile/link failed");
            return -1;
        }

        int id = nextProgramId++;
        SIGNATURE_TO_ID.put(signature, id);
        PROGRAMS.put(id, program);
        LOGGER.debug("VicColor GPU expr program cached id={} signature={}", id, signature);
        return id;
    }

    public static void clear() {
        for (Map.Entry<Integer, VicGpuBoundComputeProgram> entry : PROGRAMS.entrySet()) {
            if (entry.getKey() != VicGpuSingleGpuProfile.LITERAL_PROGRAM_ID) {
                entry.getValue().destroy();
            }
        }
        if (literalProgram != null) {
            literalProgram.destroy();
            literalProgram = null;
        }
        PROGRAMS.clear();
        SIGNATURE_TO_ID.clear();
        LOGGED_FAILURES.clear();
        nextProgramId = 1;
    }

    private static void logFailureOnce(VicGpuFormulaSignature signature, String reason) {
        String key = signature + " -> " + reason;
        if (LOGGED_FAILURES.add(key)) {
            LOGGER.warn("VicColor GPU expr compile failed (CPU fallback): {}", reason);
        }
    }
}
