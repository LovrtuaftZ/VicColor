// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import static org.lwjgl.opengl.GL32C.*;

/** Exact state boundary for the two custom passes. Leave the engine's cached state untouched. */
final class FxGl implements AutoCloseable {
    private final int program = glGetInteger(GL_CURRENT_PROGRAM);
    private final int vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
    private final int array = glGetInteger(GL_ARRAY_BUFFER_BINDING);
    private final int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
    private final int texture;
    private final boolean depth = glIsEnabled(GL_DEPTH_TEST), cull = glIsEnabled(GL_CULL_FACE);
    private final boolean blend = glIsEnabled(GL_BLEND), write = glGetBoolean(GL_DEPTH_WRITEMASK);
    private final int src = glGetInteger(GL_BLEND_SRC_RGB), dst = glGetInteger(GL_BLEND_DST_RGB);
    private final int srcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA), dstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);
    private final int equation = glGetInteger(GL_BLEND_EQUATION_RGB), alphaEq = glGetInteger(GL_BLEND_EQUATION_ALPHA);

    FxGl(boolean studio) {
        RenderSystem.assertOnRenderThread();
        glActiveTexture(GL_TEXTURE0);
        texture = glGetInteger(GL_TEXTURE_BINDING_2D);
        glEnable(GL_BLEND);
        glBlendEquation(GL_FUNC_ADD);
        glDisable(GL_CULL_FACE);
        glDepthMask(false);
        set(GL_DEPTH_TEST, !studio);
    }

    private static void set(int state, boolean enabled) {
        if (enabled) glEnable(state);
        else glDisable(state);
    }

    @Override public void close() {
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, array);
        glUseProgram(program);
        glBindTexture(GL_TEXTURE_2D, texture);
        glActiveTexture(activeTexture);
        glDepthMask(write);
        glBlendFuncSeparate(src, dst, srcAlpha, dstAlpha);
        glBlendEquationSeparate(equation, alphaEq);
        set(GL_DEPTH_TEST, depth);
        set(GL_CULL_FACE, cull);
        set(GL_BLEND, blend);
    }

    static int link(String shader) {
        int vs = 0, fs = 0, program = 0;
        try {
            vs = compile(shader + ".vsh", GL_VERTEX_SHADER);
            fs = compile(shader + ".fsh", GL_FRAGMENT_SHADER);
            program = glCreateProgram();
            glAttachShader(program, vs);
            glAttachShader(program, fs);
            glLinkProgram(program);
            if (glGetProgrami(program, GL_LINK_STATUS) == GL_FALSE) {
                throw new IllegalStateException(shader + ": " + glGetProgramInfoLog(program));
            }
            return program;
        } catch (RuntimeException e) {
            if (program != 0) glDeleteProgram(program);
            throw e;
        } finally {
            if (vs != 0) glDeleteShader(vs);
            if (fs != 0) glDeleteShader(fs);
        }
    }

    private static int compile(String file, int stage) {
        var id = new ResourceLocation("viccolor", "shaders/core/" + file);
        String source;
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(id)) {
            source = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) { throw new IllegalStateException(file, e); }
        int shader = glCreateShader(stage);
        glShaderSource(shader, source);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) {
            String error = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new IllegalStateException(file + ": " + error);
        }
        return shader;
    }
}
