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

/** GPU 视锥剔除 Compute 程序。 */
final class VicGpuBoundCullProgram {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation SOURCE =
            new ResourceLocation("viccolor", "shaders/core/vic_particle_cull.comp");

    private int programId = -1;
    private int activeCountLoc = -1;
    private int particleTypeFilterLoc = -1;
    private int cameraPosLoc = -1;
    private int clipMatLoc = -1;

    boolean isValid() {
        return programId >= 0;
    }

    static VicGpuBoundCullProgram load(ResourceProvider provider) {
        VicGpuBoundCullProgram program = new VicGpuBoundCullProgram();
        try {
            program.programId = program.linkCompute(readResource(provider, SOURCE));
            program.cacheUniforms();
            LOGGER.info("VicColor GPU cull compute shader loaded");
        } catch (Exception ex) {
            program.destroy();
            LOGGER.error("Failed to load VicColor GPU cull compute shader", ex);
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

    void setParticleTypeFilter(int typeHash) {
        if (particleTypeFilterLoc >= 0) {
            GL20.glUniform1f(particleTypeFilterLoc, (float) typeHash);
        }
    }

    void setCameraPos(double x, double y, double z) {
        if (cameraPosLoc >= 0) {
            GL43.glUniform3f(cameraPosLoc, (float) x, (float) y, (float) z);
        }
    }

    void setClipMatrix(float[] clip16) {
        if (clipMatLoc >= 0 && clip16 != null && clip16.length >= 16) {
            GL43.glUniformMatrix4fv(clipMatLoc, false, clip16);
        }
    }

    void destroy() {
        if (programId >= 0) {
            GL43.glDeleteProgram(programId);
            programId = -1;
        }
        activeCountLoc = -1;
        particleTypeFilterLoc = -1;
        cameraPosLoc = -1;
        clipMatLoc = -1;
    }

    private void cacheUniforms() {
        activeCountLoc = GL43.glGetUniformLocation(programId, "uActiveCount");
        particleTypeFilterLoc = GL43.glGetUniformLocation(programId, "uParticleTypeFilter");
        cameraPosLoc = GL43.glGetUniformLocation(programId, "uCameraPos");
        clipMatLoc = GL43.glGetUniformLocation(programId, "uClipMat");
    }

    private int linkCompute(String source) throws IOException {
        int shader = GL43.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL43.glShaderSource(shader, source);
        GL43.glCompileShader(shader);
        if (GL43.glGetShaderi(shader, GL43.GL_COMPILE_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetShaderInfoLog(shader);
            GL43.glDeleteShader(shader);
            throw new IOException("Cull compute compile failed: " + log);
        }
        int program = GL43.glCreateProgram();
        GL43.glAttachShader(program, shader);
        GL43.glLinkProgram(program);
        if (GL43.glGetProgrami(program, GL43.GL_LINK_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetProgramInfoLog(program);
            GL43.glDeleteProgram(program);
            GL43.glDeleteShader(shader);
            throw new IOException("Cull compute link failed: " + log);
        }
        GL43.glDetachShader(program, shader);
        GL43.glDeleteShader(shader);
        return program;
    }

    private static String readResource(ResourceProvider provider, ResourceLocation location) throws IOException {
        Resource resource = provider.getResourceOrThrow(location);
        try (InputStream input = resource.open()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
