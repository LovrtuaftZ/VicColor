// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.VicColorFabric;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

/** 序列视频贴图面片 RenderType（POSITION_TEX_COLOR）。 */
public final class VicParticleSequenceRenderTypes {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final RenderPipeline SEQUENCE_PIPELINE =
            RenderPipelines.register(
                    RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                            .withLocation(
                                    Identifier.fromNamespaceAndPath(
                                            VicColorFabric.MOD_ID, "pipeline/sequence_video"))
                            .withVertexShader("core/position_tex_color")
                            .withFragmentShader("core/position_tex_color")
                            .withSampler("Sampler0")
                            .withVertexFormat(
                                    DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                            .withCull(false)
                            .withDepthStencilState(DepthStencilState.DEFAULT)
                            .build());

    private static final Map<Identifier, RenderType> CACHE = new ConcurrentHashMap<>();

    private VicParticleSequenceRenderTypes() {}

    public static void bootstrap() {
        registerIrisPipeline(SEQUENCE_PIPELINE);
    }

    public static RenderType of(Identifier texture) {
        return CACHE.computeIfAbsent(
                texture,
                id ->
                        RenderType.create(
                                "viccolor_sequence/" + safeName(id),
                                RenderSetup.builder(SEQUENCE_PIPELINE)
                                        .withTexture("Sampler0", id)
                                        .sortOnUpload()
                                        .createRenderSetup()));
    }

    public static void invalidate(Identifier texture) {
        CACHE.remove(texture);
    }

    private static String safeName(Identifier id) {
        return (id.getNamespace() + "_" + id.getPath())
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_\\-./]", "_");
    }

    private static void registerIrisPipeline(RenderPipeline pipeline) {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return;
        }
        try {
            Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object irisApi = irisApiClass.getMethod("getInstance").invoke(null);
            Class<?> irisProgramClass = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            @SuppressWarnings({"rawtypes", "unchecked"})
            Object basicProgram = Enum.valueOf((Class<? extends Enum>) irisProgramClass, "BASIC");
            irisApiClass
                    .getMethod("assignPipeline", RenderPipeline.class, irisProgramClass)
                    .invoke(irisApi, pipeline, basicProgram);
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn(
                    "VicColor: Iris assignPipeline for sequence video failed ({})",
                    exception.toString());
        }
    }
}
