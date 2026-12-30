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
import org.slf4j.Logger;

/** 直接通过 LWJGL 编译链接着色器，绕过 Iris 对 {@code Program.compileShader} 的拦截。 */
final class VicGpuRawShaderProgram implements VicGpuInstancedUniforms.Locations {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ResourceLocation VERTEX_SOURCE =
            new ResourceLocation("viccolor", "shaders/core/vic_particle_instanced.vsh");
    private static final ResourceLocation FRAGMENT_SOURCE =
            new ResourceLocation("viccolor", "shaders/core/vic_particle_instanced.fsh");

    private int programId = -1;
    private int modelViewLoc = -1;
    private int projLoc = -1;
    private int billboardLoc = -1;
    private int colorModLoc = -1;
    private int fogStartLoc = -1;
    private int fogEndLoc = -1;
    private int fogColorLoc = -1;
    private int fogShapeLoc = -1;
    private int sampler0Loc = -1;
    private int sampler2Loc = -1;
    private int irisModeLoc = -1;
    private int emissiveStrengthLoc = -1;
    private int viewSpaceBillboardLoc = -1;
    private int renderPassLoc = -1;

    boolean isValid() {
        return programId >= 0;
    }

    void load(ResourceProvider provider) {
        destroy();
        try {
            String vertexSource = readResource(provider, VERTEX_SOURCE);
            String fragmentSource = readResource(provider, FRAGMENT_SOURCE);
            int vertexShader = compileShader(GL20.GL_VERTEX_SHADER, vertexSource);
            int fragmentShader = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentSource);
            programId = GL20.glCreateProgram();
            GL20.glBindAttribLocation(programId, 0, "Position");
            GL20.glBindAttribLocation(programId, 1, "UV0");
            GL20.glBindAttribLocation(programId, 2, "InstanceCenter");
            GL20.glBindAttribLocation(programId, 3, "InstanceScale");
            GL20.glBindAttribLocation(programId, 4, "InstanceColor");
            GL20.glBindAttribLocation(programId, 5, "InstanceUV2");
            GL20.glAttachShader(programId, vertexShader);
            GL20.glAttachShader(programId, fragmentShader);
            GL20.glLinkProgram(programId);
            if (GL20.glGetProgrami(programId, GL20.GL_LINK_STATUS) == GL20.GL_FALSE) {
                throw new IOException("Program link failed: " + GL20.glGetProgramInfoLog(programId));
            }
            GL20.glDetachShader(programId, vertexShader);
            GL20.glDetachShader(programId, fragmentShader);
            GL20.glDeleteShader(vertexShader);
            GL20.glDeleteShader(fragmentShader);
            cacheUniformLocations();
            LOGGER.info("VicColor instanced particle shader loaded (raw GL path)");
        } catch (Exception exception) {
            destroy();
            LOGGER.error("Failed to load VicColor instanced particle shader via raw GL", exception);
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

    int modelViewLoc() {
        return modelViewLoc;
    }

    int projLoc() {
        return projLoc;
    }

    int billboardLoc() {
        return billboardLoc;
    }

    int viewSpaceBillboardLoc() {
        return viewSpaceBillboardLoc;
    }

    int renderPassLoc() {
        return renderPassLoc;
    }

    @Override
    public int colorModLoc() {
        return colorModLoc;
    }

    @Override
    public int fogStartLoc() {
        return fogStartLoc;
    }

    @Override
    public int fogEndLoc() {
        return fogEndLoc;
    }

    @Override
    public int fogColorLoc() {
        return fogColorLoc;
    }

    int fogShapeLoc() {
        return fogShapeLoc;
    }

    int sampler0Loc() {
        return sampler0Loc;
    }

    int sampler2Loc() {
        return sampler2Loc;
    }

    @Override
    public int irisModeLoc() {
        return irisModeLoc;
    }

    @Override
    public int emissiveStrengthLoc() {
        return emissiveStrengthLoc;
    }

    void destroy() {
        if (programId >= 0) {
            GL20.glDeleteProgram(programId);
            programId = -1;
        }
    }

    private void cacheUniformLocations() {
        modelViewLoc = GL20.glGetUniformLocation(programId, "ModelViewMat");
        projLoc = GL20.glGetUniformLocation(programId, "ProjMat");
        billboardLoc = GL20.glGetUniformLocation(programId, "BillboardMat");
        colorModLoc = GL20.glGetUniformLocation(programId, "ColorModulator");
        fogStartLoc = GL20.glGetUniformLocation(programId, "FogStart");
        fogEndLoc = GL20.glGetUniformLocation(programId, "FogEnd");
        fogColorLoc = GL20.glGetUniformLocation(programId, "FogColor");
        fogShapeLoc = GL20.glGetUniformLocation(programId, "FogShape");
        sampler0Loc = GL20.glGetUniformLocation(programId, "Sampler0");
        sampler2Loc = GL20.glGetUniformLocation(programId, "Sampler2");
        irisModeLoc = GL20.glGetUniformLocation(programId, "IrisMode");
        emissiveStrengthLoc = GL20.glGetUniformLocation(programId, "EmissiveStrength");
        viewSpaceBillboardLoc = GL20.glGetUniformLocation(programId, "ViewSpaceBillboard");
        renderPassLoc = GL20.glGetUniformLocation(programId, "RenderPass");
    }

    private static String readResource(ResourceProvider provider, ResourceLocation location)
            throws IOException {
        Resource resource = provider.getResourceOrThrow(location);
        try (InputStream input = resource.open()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static int compileShader(int type, String source) throws IOException {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL20.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader);
            GL20.glDeleteShader(shader);
            throw new IOException("Shader compile failed: " + log);
        }
        return shader;
    }
}
