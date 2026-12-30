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
import org.joml.Vector3f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL43;
import org.slf4j.Logger;

/** P5：Refresh 点云 Y 旋转 + 实例 layout 打包 compute。 */
final class VicRefreshBoundTransformProgram {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation SOURCE =
            new ResourceLocation("viccolor", "shaders/core/vic_refresh_transform.comp");

    private int programId = -1;
    private int pointCountLoc = -1;
    private int outputBaseLoc = -1;
    private int strideLoc = -1;
    private int templateCountLoc = -1;
    private int originLoc = -1;
    private int cosAngleLoc = -1;
    private int sinAngleLoc = -1;
    private int cameraLoc = -1;
    private int baseQuadSizeLoc = -1;
    private int packedLightLoc = -1;

    boolean isValid() {
        return programId >= 0;
    }

    static VicRefreshBoundTransformProgram load(ResourceProvider provider) {
        VicRefreshBoundTransformProgram program = new VicRefreshBoundTransformProgram();
        try {
            String source = readResource(provider, SOURCE);
            int shader = compileCompute(source);
            program.programId = GL43.glCreateProgram();
            GL43.glAttachShader(program.programId, shader);
            GL43.glLinkProgram(program.programId);
            if (GL43.glGetProgrami(program.programId, GL43.GL_LINK_STATUS) == GL20.GL_FALSE) {
                throw new IOException(
                        "Refresh transform link failed: "
                                + GL43.glGetProgramInfoLog(program.programId));
            }
            GL43.glDetachShader(program.programId, shader);
            GL43.glDeleteShader(shader);
            program.cacheUniforms();
            LOGGER.info("VicColor Refresh GPU transform compute loaded");
        } catch (Exception ex) {
            program.destroy();
            LOGGER.error("Failed to load VicColor refresh transform compute", ex);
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

    void setDispatchParams(
            int pointCount,
            int outputBaseIndex,
            int stride,
            int templateCount,
            double originX,
            double originY,
            double originZ,
            double cosAngleY,
            double sinAngleY,
            double camX,
            double camY,
            double camZ,
            float baseQuadSize,
            int blockLight,
            int skyLight) {
        if (pointCountLoc >= 0) {
            GL43.glUniform1ui(pointCountLoc, pointCount);
        }
        if (outputBaseLoc >= 0) {
            GL43.glUniform1ui(outputBaseLoc, outputBaseIndex);
        }
        if (strideLoc >= 0) {
            GL43.glUniform1ui(strideLoc, Math.max(1, stride));
        }
        if (templateCountLoc >= 0) {
            GL43.glUniform1ui(templateCountLoc, Math.max(0, templateCount));
        }
        if (originLoc >= 0) {
            GL43.glUniform3f(originLoc, (float) originX, (float) originY, (float) originZ);
        }
        if (cosAngleLoc >= 0) {
            GL43.glUniform1f(cosAngleLoc, (float) cosAngleY);
        }
        if (sinAngleLoc >= 0) {
            GL43.glUniform1f(sinAngleLoc, (float) sinAngleY);
        }
        if (cameraLoc >= 0) {
            GL43.glUniform3f(cameraLoc, (float) camX, (float) camY, (float) camZ);
        }
        if (baseQuadSizeLoc >= 0) {
            GL43.glUniform1f(baseQuadSizeLoc, baseQuadSize);
        }
        if (packedLightLoc >= 0) {
            GL43.glUniform2ui(packedLightLoc, blockLight & 0xFFFF, skyLight & 0xFFFF);
        }
    }

    void destroy() {
        if (programId >= 0) {
            GL43.glDeleteProgram(programId);
            programId = -1;
        }
        pointCountLoc = -1;
        outputBaseLoc = -1;
        strideLoc = -1;
        templateCountLoc = -1;
        originLoc = -1;
        cosAngleLoc = -1;
        sinAngleLoc = -1;
        cameraLoc = -1;
        baseQuadSizeLoc = -1;
        packedLightLoc = -1;
    }

    private void cacheUniforms() {
        pointCountLoc = GL43.glGetUniformLocation(programId, "uPointCount");
        outputBaseLoc = GL43.glGetUniformLocation(programId, "uOutputBaseIndex");
        strideLoc = GL43.glGetUniformLocation(programId, "uStride");
        templateCountLoc = GL43.glGetUniformLocation(programId, "uTemplateCount");
        originLoc = GL43.glGetUniformLocation(programId, "uOrigin");
        cosAngleLoc = GL43.glGetUniformLocation(programId, "uCosAngleY");
        sinAngleLoc = GL43.glGetUniformLocation(programId, "uSinAngleY");
        cameraLoc = GL43.glGetUniformLocation(programId, "uCamera");
        baseQuadSizeLoc = GL43.glGetUniformLocation(programId, "uBaseQuadSize");
        packedLightLoc = GL43.glGetUniformLocation(programId, "uPackedLight");
    }

    private static int compileCompute(String source) throws IOException {
        int shader = GL43.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL43.glShaderSource(shader, source);
        GL43.glCompileShader(shader);
        if (GL43.glGetShaderi(shader, GL43.GL_COMPILE_STATUS) == GL20.GL_FALSE) {
            String log = GL43.glGetShaderInfoLog(shader);
            GL43.glDeleteShader(shader);
            throw new IOException("Refresh transform compile failed: " + log);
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
