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

/** Raw GL 编译 Compute Shader（绕过 Iris 对 MC Program 的拦截）。 */
final class VicGpuRawComputeProgram {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation COMPUTE_SOURCE =
            new ResourceLocation("viccolor", "shaders/core/vic_particle_compute.comp");

    private int programId = -1;
    private int activeCountLoc = -1;

    boolean isValid() {
        return programId >= 0;
    }

    void load(ResourceProvider provider) {
        destroy();
        try {
            String source = readResource(provider, COMPUTE_SOURCE);
            int shader = compileCompute(source);
            programId = GL43.glCreateProgram();
            GL43.glAttachShader(programId, shader);
            GL43.glLinkProgram(programId);
            if (GL43.glGetProgrami(programId, GL43.GL_LINK_STATUS) == GL20.GL_FALSE) {
                throw new IOException("Compute link failed: " + GL43.glGetProgramInfoLog(programId));
            }
            GL43.glDetachShader(programId, shader);
            GL43.glDeleteShader(shader);
            activeCountLoc = GL43.glGetUniformLocation(programId, "uActiveCount");
            LOGGER.info("VicColor GPU compute shader loaded");
        } catch (Exception exception) {
            destroy();
            LOGGER.error("Failed to load VicColor compute shader", exception);
        }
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

    void destroy() {
        if (programId >= 0) {
            GL43.glDeleteProgram(programId);
            programId = -1;
        }
        activeCountLoc = -1;
    }

    private static int compileCompute(String source) throws IOException {
        int shader = GL43.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL43.glShaderSource(shader, source);
        GL43.glCompileShader(shader);
        if (GL43.glGetShaderi(shader, GL43.GL_COMPILE_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetShaderInfoLog(shader);
            GL43.glDeleteShader(shader);
            throw new IOException("Compute compile failed: " + log);
        }
        return shader;
    }

    private static String readResource(ResourceProvider provider, ResourceLocation location)
            throws IOException {
        Resource resource = provider.getResourceOrThrow(location);
        try (InputStream input = resource.open()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
