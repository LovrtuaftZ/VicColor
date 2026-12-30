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

/** P3：将 GPU visibleCount 写入间接绘制命令，draw 路径零 CPU 回读。 */
final class VicGpuCullFinalizeProgram {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation SOURCE =
            new ResourceLocation("viccolor", "shaders/core/vic_particle_cull_finalize.comp");

    private int programId = -1;

    boolean isValid() {
        return programId >= 0;
    }

    static VicGpuCullFinalizeProgram load(ResourceProvider provider) {
        VicGpuCullFinalizeProgram program = new VicGpuCullFinalizeProgram();
        try {
            program.programId = linkCompute(readResource(provider, SOURCE));
            LOGGER.info("VicColor GPU cull finalize compute shader loaded");
        } catch (Exception ex) {
            program.destroy();
            LOGGER.error("Failed to load VicColor GPU cull finalize compute shader", ex);
        }
        return program;
    }

    void dispatch() {
        if (programId < 0) {
            return;
        }
        GlStateManager._glUseProgram(programId);
        GL43.glDispatchCompute(1, 1, 1);
        GlStateManager._glUseProgram(0);
    }

    void destroy() {
        if (programId >= 0) {
            GL43.glDeleteProgram(programId);
            programId = -1;
        }
    }

    private static int linkCompute(String source) throws IOException {
        int shader = GL43.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL43.glShaderSource(shader, source);
        GL43.glCompileShader(shader);
        if (GL43.glGetShaderi(shader, GL43.GL_COMPILE_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetShaderInfoLog(shader);
            GL43.glDeleteShader(shader);
            throw new IOException("Cull finalize compile failed: " + log);
        }
        int program = GL43.glCreateProgram();
        GL43.glAttachShader(program, shader);
        GL43.glLinkProgram(program);
        if (GL43.glGetProgrami(program, GL43.GL_LINK_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetProgramInfoLog(program);
            GL43.glDeleteProgram(program);
            GL43.glDeleteShader(shader);
            throw new IOException("Cull finalize link failed: " + log);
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
