// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu.expr;

import com.viccolor.viccolor.vicparticle.VicParticleCompiledFormula;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;

/** 将公式 GLSL 片段注入 Compute 模板。 */
public final class VicGpuComputeShaderBuilder {

    private static final ResourceLocation TEMPLATE =
            new ResourceLocation("viccolor", "shaders/core/vic_particle_compute_expr_template.comp");

    private VicGpuComputeShaderBuilder() {}

    public static BuildResult build(
            ResourceProvider provider,
            VicParticleCompiledFormula motionX,
            VicParticleCompiledFormula motionY,
            VicParticleCompiledFormula motionZ,
            VicParticleCompiledFormula colorR,
            VicParticleCompiledFormula colorG,
            VicParticleCompiledFormula colorB,
            VicParticleCompiledFormula colorA,
            VicParticleCompiledFormula scale) {
        VicGpuExprCompileResult fx = VicGpuExprChannelCompiler.compileChannel(motionX, false);
        VicGpuExprCompileResult fy = VicGpuExprChannelCompiler.compileChannel(motionY, false);
        VicGpuExprCompileResult fz = VicGpuExprChannelCompiler.compileChannel(motionZ, false);
        VicGpuExprCompileResult cr = VicGpuExprChannelCompiler.compileChannel(colorR, true);
        VicGpuExprCompileResult cg = VicGpuExprChannelCompiler.compileChannel(colorG, true);
        VicGpuExprCompileResult cb = VicGpuExprChannelCompiler.compileChannel(colorB, true);
        VicGpuExprCompileResult ca = VicGpuExprChannelCompiler.compileChannel(colorA, true);
        VicGpuExprCompileResult sc = VicGpuExprChannelCompiler.compileChannel(scale, true);

        if (!fx.isSuccess()) {
            return BuildResult.fail("exprCurrentX: " + fx.failureReason());
        }
        if (!fy.isSuccess()) {
            return BuildResult.fail("exprCurrentY: " + fy.failureReason());
        }
        if (!fz.isSuccess()) {
            return BuildResult.fail("exprCurrentZ: " + fz.failureReason());
        }
        if (!cr.isSuccess()) {
            return BuildResult.fail("colorR: " + cr.failureReason());
        }
        if (!cg.isSuccess()) {
            return BuildResult.fail("colorG: " + cg.failureReason());
        }
        if (!cb.isSuccess()) {
            return BuildResult.fail("colorB: " + cb.failureReason());
        }
        if (!ca.isSuccess()) {
            return BuildResult.fail("colorA: " + ca.failureReason());
        }
        if (!sc.isSuccess()) {
            return BuildResult.fail("particleScale: " + sc.failureReason());
        }

        try {
            String template = readResource(provider, TEMPLATE);
            String source =
                    template.replace("@FORMULA_X@", fx.glslExpression())
                            .replace("@FORMULA_Y@", fy.glslExpression())
                            .replace("@FORMULA_Z@", fz.glslExpression())
                            .replace("@COLOR_R@", cr.glslExpression())
                            .replace("@COLOR_G@", cg.glslExpression())
                            .replace("@COLOR_B@", cb.glslExpression())
                            .replace("@COLOR_A@", ca.glslExpression())
                            .replace("@SCALE@", sc.glslExpression());
            return BuildResult.ok(source);
        } catch (IOException ex) {
            return BuildResult.fail("template read: " + ex.getMessage());
        }
    }

    private static String readResource(ResourceProvider provider, ResourceLocation location)
            throws IOException {
        Resource resource = provider.getResourceOrThrow(location);
        try (InputStream input = resource.open()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static final class BuildResult {
        private final boolean success;
        private final String source;
        private final String failureReason;

        private BuildResult(boolean success, String source, String failureReason) {
            this.success = success;
            this.source = source;
            this.failureReason = failureReason;
        }

        static BuildResult ok(String source) {
            return new BuildResult(true, source, null);
        }

        static BuildResult fail(String reason) {
            return new BuildResult(false, null, reason);
        }

        public boolean isSuccess() {
            return success;
        }

        public String source() {
            return source;
        }

        public String failureReason() {
            return failureReason;
        }
    }
}
