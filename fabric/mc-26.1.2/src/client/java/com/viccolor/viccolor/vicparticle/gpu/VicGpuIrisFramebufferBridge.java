// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/**
 * Iris 粒子阶段 FBO 绑定（参考 Nebula {@code IrisBridge}），使 raw GL instancing 写入光影合成管线。
 *
 * <p>绑定顺序：当前 Iris 程序 FBO → Pipeline gbuffer → Sodium translucent（兜底）。
 */
final class VicGpuIrisFramebufferBridge {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int[] GBUFFER_DRAW_BUFFERS = new int[] {0};

    private static final boolean IRIS_MOD_PRESENT =
            FabricLoader.getInstance().isModLoaded("iris");
    private static boolean reflectionAttempted;
    private static boolean pipelineReflectionReady;
    private static boolean loggedBind;
    private static boolean loggedUnavailable;

    private static Object pipelineManager;
    private static Method getPipelineMethod;
    private static Method getSodiumPipelineMethod;
    private static Method getTranslucentFramebufferMethod;
    private static Method framebufferBindMethod;

    private static Field pipelineRenderTargetsField;
    private static Field pipelineIsBeforeTranslucentField;
    private static Method getFlippedAfterPrepareMethod;
    private static Method getFlippedAfterTranslucentMethod;
    private static Method renderTargetsCreateGbufferMethod;

    private static Method getPipelineManagerMethod;
    private static final Map<Class<?>, Field> framebufferFieldCache = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> getProgramMethodCache = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> framebufferBindMethodCache = new ConcurrentHashMap<>();

    private VicGpuIrisFramebufferBridge() {}

    /** Pipeline gbuffer 反射是否就绪（无 Iris 时视为可用，由上层跳过 FBO 绑定）。 */
    static boolean isReflectionReady() {
        if (!IRIS_MOD_PRESENT) {
            return true;
        }
        ensureReflection();
        return pipelineReflectionReady;
    }

    /**
     * 绑定 Iris gbuffer FBO，供不透明自定义几何（如色度块）写入光影合成管线。
     *
     * @return 是否成功绑定
     */
    static boolean bindGbufferFramebuffer() {
        if (!VicGpuShaderPackCompat.isShaderPackInUse()) {
            return false;
        }
        return attemptBindPipelineGbufferFramebuffer();
    }

    /**
     * 绑定 Iris 粒子/半透明 FBO（与 Nebula {@code IrisBridge#bindTranslucentFramebuffer} 同序）。
     * 禁止优先 gbuffer：写入 gbuffer 不会被半透明合成读取，粒子不可见。
     */
    static boolean bindParticleFramebuffer() {
        if (!VicGpuShaderPackCompat.isShaderPackInUse()) {
            return false;
        }
        if (attemptBindSodiumTranslucentFramebuffer()) {
            return true;
        }
        if (bindFromActiveShader()) {
            return true;
        }
        logUnavailableOnce();
        return false;
    }

    /** @deprecated 使用 {@link #bindParticleFramebuffer()} */
    static boolean bindTranslucentFramebuffer() {
        return bindParticleFramebuffer();
    }

    private static void ensureReflection() {
        if (reflectionAttempted || !IRIS_MOD_PRESENT) {
            return;
        }
        reflectionAttempted = true;
        try {
            Class<?> irisClass = Class.forName("net.irisshaders.iris.Iris");
            getPipelineManagerMethod = irisClass.getMethod("getPipelineManager");
            pipelineManager = getPipelineManagerMethod.invoke(null);
            if (pipelineManager != null) {
                getPipelineMethod = pipelineManager.getClass().getMethod("getPipelineNullable");
            }

            Class<?> pipelineClass = Class.forName("net.irisshaders.iris.pipeline.IrisRenderingPipeline");
            pipelineRenderTargetsField = pipelineClass.getDeclaredField("renderTargets");
            pipelineRenderTargetsField.setAccessible(true);
            pipelineIsBeforeTranslucentField = pipelineClass.getDeclaredField("isBeforeTranslucent");
            pipelineIsBeforeTranslucentField.setAccessible(true);
            getFlippedAfterPrepareMethod = pipelineClass.getMethod("getFlippedAfterPrepare");
            getFlippedAfterTranslucentMethod = pipelineClass.getMethod("getFlippedAfterTranslucent");

            Class<?> renderTargetsClass =
                    Class.forName("net.irisshaders.iris.targets.RenderTargets");
            Class<?> immutableSetClass = Class.forName("com.google.common.collect.ImmutableSet");
            renderTargetsCreateGbufferMethod =
                    renderTargetsClass.getMethod(
                            "createGbufferFramebuffer", immutableSetClass, int[].class);

            getSodiumPipelineMethod = pipelineClass.getMethod("getSodiumTerrainPipeline");

            Class<?> sodiumPipelineClass =
                    Class.forName("net.irisshaders.iris.pipeline.SodiumTerrainPipeline");
            getTranslucentFramebufferMethod =
                    sodiumPipelineClass.getMethod("getTranslucentFramebuffer");

            Class<?> framebufferClass =
                    Class.forName("net.irisshaders.iris.gl.framebuffer.GlFramebuffer");
            framebufferBindMethod = framebufferClass.getMethod("bind");
            pipelineReflectionReady = true;
        } catch (ReflectiveOperationException exception) {
            pipelineReflectionReady = false;
            LOGGER.warn("VicColor: Iris FBO reflection unavailable ({})", exception.toString());
        }
    }

    private static boolean bindFromActiveShader() {
        ensureReflection();
        try {
            Object active = null;
            if (pipelineManager != null && getPipelineMethod != null) {
                active = getPipelineMethod.invoke(pipelineManager);
            }
            if (active == null) {
                return false;
            }

            Field framebufferField = framebufferFieldCache.get(active.getClass());
            if (framebufferField == null) {
                Method getProgram =
                        getProgramMethodCache.computeIfAbsent(
                                active.getClass(),
                                clazz -> {
                                    try {
                                        return clazz.getMethod("getProgram");
                                    } catch (NoSuchMethodException ignored) {
                                        return null;
                                    }
                                });
                if (getProgram != null) {
                    Object program = getProgram.invoke(active);
                    if (program != null) {
                        active = program;
                        framebufferField = framebufferFieldCache.get(active.getClass());
                    }
                }
            }

            if (framebufferField == null) {
                Class<?> current = active.getClass();
                Class<?> key = current;
                while (current != null) {
                    try {
                        Field field = current.getDeclaredField("writingToAfterTranslucent");
                        field.setAccessible(true);
                        framebufferFieldCache.put(key, field);
                        framebufferField = field;
                        break;
                    } catch (NoSuchFieldException ignored) {
                        current = current.getSuperclass();
                    }
                }
            }

            if (framebufferField == null) {
                return false;
            }

            Object framebuffer = framebufferField.get(active);
            if (framebuffer == null) {
                return false;
            }

            Method bindMethod =
                    framebufferBindMethodCache.computeIfAbsent(
                            framebuffer.getClass(),
                            clazz -> {
                                try {
                                    Method method = clazz.getMethod("bind");
                                    method.setAccessible(true);
                                    return method;
                                } catch (NoSuchMethodException ignored) {
                                    return null;
                                }
                            });
            if (bindMethod == null) {
                return false;
            }
            bindMethod.invoke(framebuffer);
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
            logBindOnce("active-shader");
            return true;
        } catch (ReflectiveOperationException exception) {
            LOGGER.debug("VicColor: Iris active-shader FBO bind failed ({})", exception.toString());
            return false;
        }
    }

    private static boolean attemptBindPipelineGbufferFramebuffer() {
        ensureReflection();
        if (pipelineManager == null
                || getPipelineMethod == null
                || pipelineRenderTargetsField == null
                || pipelineIsBeforeTranslucentField == null
                || getFlippedAfterPrepareMethod == null
                || getFlippedAfterTranslucentMethod == null
                || renderTargetsCreateGbufferMethod == null
                || framebufferBindMethod == null) {
            return false;
        }
        try {
            Object pipeline = getPipelineMethod.invoke(pipelineManager);
            if (pipeline == null
                    || !pipeline.getClass().getName().contains("IrisRenderingPipeline")) {
                return false;
            }
            Object renderTargets = pipelineRenderTargetsField.get(pipeline);
            if (renderTargets == null) {
                return false;
            }
            boolean beforeTranslucent = pipelineIsBeforeTranslucentField.getBoolean(pipeline);
            Object flipped =
                    beforeTranslucent
                            ? getFlippedAfterPrepareMethod.invoke(pipeline)
                            : getFlippedAfterTranslucentMethod.invoke(pipeline);
            Object framebuffer =
                    renderTargetsCreateGbufferMethod.invoke(
                            renderTargets, flipped, GBUFFER_DRAW_BUFFERS);
            if (framebuffer == null) {
                return false;
            }
            framebufferBindMethod.invoke(framebuffer);
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
            logBindOnce("pipeline-gbuffer");
            return true;
        } catch (ReflectiveOperationException exception) {
            LOGGER.debug("VicColor: Iris pipeline gbuffer bind failed ({})", exception.toString());
            return false;
        }
    }

    private static boolean attemptBindSodiumTranslucentFramebuffer() {
        ensureReflection();
        if (pipelineManager == null
                || getPipelineMethod == null
                || getSodiumPipelineMethod == null
                || getTranslucentFramebufferMethod == null
                || framebufferBindMethod == null) {
            return false;
        }
        try {
            Object pipeline = getPipelineMethod.invoke(pipelineManager);
            if (pipeline != null
                    && pipeline.getClass().getName().contains("IrisRenderingPipeline")) {
                Object sodiumPipeline = getSodiumPipelineMethod.invoke(pipeline);
                if (sodiumPipeline != null) {
                    Object framebuffer = getTranslucentFramebufferMethod.invoke(sodiumPipeline);
                    if (framebuffer != null) {
                        framebufferBindMethod.invoke(framebuffer);
                        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
                        logBindOnce("sodium-translucent");
                        return true;
                    }
                }
            }
        } catch (ReflectiveOperationException exception) {
            LOGGER.debug(
                    "VicColor: Iris Sodium translucent FBO bind failed ({})", exception.toString());
        }
        return false;
    }

    private static void logBindOnce(String source) {
        if (!loggedBind) {
            loggedBind = true;
            LOGGER.info("VicColor P1: Iris particle FBO bound via {} for instancing", source);
        }
    }

    private static void logUnavailableOnce() {
        if (!loggedUnavailable) {
            loggedUnavailable = true;
            LOGGER.info(
                    "VicColor P1: Iris particle FBO unavailable — instancing falls back to BufferBuilder");
        }
    }

    static void invalidateLog() {
        loggedBind = false;
        loggedUnavailable = false;
    }
}
