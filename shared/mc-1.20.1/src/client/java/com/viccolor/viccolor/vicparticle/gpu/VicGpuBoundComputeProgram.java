// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL43;
import org.slf4j.Logger;

/** 已编译并绑定 uniform 位置的 Compute 程序。 */
final class VicGpuBoundComputeProgram {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation LITERAL_SOURCE =
            new ResourceLocation("viccolor", "shaders/core/vic_particle_compute.comp");

    private int programId = -1;
    private int activeCountLoc = -1;
    private int programIdLoc = -1;
    private int worldTickLoc = -1;
    private boolean exprVariant;

    boolean isValid() {
        return programId >= 0;
    }

    static VicGpuBoundComputeProgram loadLiteral(ResourceProvider provider) {
        VicGpuBoundComputeProgram program = new VicGpuBoundComputeProgram();
        program.exprVariant = false;
        try {
            program.programId = program.linkCompute(readResource(provider, LITERAL_SOURCE));
            program.cacheUniforms();
            LOGGER.info("VicColor GPU literal compute shader loaded");
        } catch (Exception ex) {
            program.destroy();
            LOGGER.error("Failed to load VicColor literal compute shader", ex);
        }
        return program;
    }

    static VicGpuBoundComputeProgram compileExpr(String source) {
        VicGpuBoundComputeProgram program = new VicGpuBoundComputeProgram();
        program.exprVariant = true;
        try {
            program.programId = program.linkCompute(source);
            program.cacheUniforms();
        } catch (Exception ex) {
            program.destroy();
            LOGGER.debug("VicColor GPU expr compute compile failed: {}", ex.getMessage());
        }
        return program;
    }

    void bind() {
        if (programId >= 0) {
            GlStateManager._glUseProgram(programId);
        }
    }

    void unbind() {
        GlStateManager._glUseProgram(0);
    }

    void setActiveCount(int count) {
        if (activeCountLoc >= 0) {
            GL43.glUniform1ui(activeCountLoc, count);
        }
    }

    void setProgramId(int id) {
        if (programIdLoc >= 0) {
            GL43.glUniform1ui(programIdLoc, id);
        }
    }

    void setWorldTick(long tick) {
        if (worldTickLoc >= 0) {
            GL43.glUniform1f(worldTickLoc, (float) tick);
        }
    }

    void destroy() {
        if (programId >= 0) {
            GL43.glDeleteProgram(programId);
            programId = -1;
        }
        activeCountLoc = -1;
        programIdLoc = -1;
        worldTickLoc = -1;
    }

    private void cacheUniforms() {
        activeCountLoc = GL43.glGetUniformLocation(programId, "uActiveCount");
        if (exprVariant) {
            programIdLoc = GL43.glGetUniformLocation(programId, "uProgramId");
            worldTickLoc = GL43.glGetUniformLocation(programId, "uWorldTick");
        }
    }

    private int linkCompute(String source) throws IOException {
        int shader = GL43.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL43.glShaderSource(shader, source);
        GL43.glCompileShader(shader);
        if (GL43.glGetShaderi(shader, GL43.GL_COMPILE_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetShaderInfoLog(shader);
            GL43.glDeleteShader(shader);
            throw new IOException("Compute compile failed: " + log);
        }
        int program = GL43.glCreateProgram();
        GL43.glAttachShader(program, shader);
        GL43.glLinkProgram(program);
        if (GL43.glGetProgrami(program, GL43.GL_LINK_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetProgramInfoLog(program);
            GL43.glDeleteProgram(program);
            GL43.glDeleteShader(shader);
            throw new IOException("Compute link failed: " + log);
        }
        GL43.glDetachShader(program, shader);
        GL43.glDeleteShader(shader);
        return program;
    }

    private static String readResource(ResourceProvider provider, ResourceLocation location)
            throws IOException {
        Resource resource = provider.getResourceOrThrow(location);
        try (InputStream input = resource.open()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
