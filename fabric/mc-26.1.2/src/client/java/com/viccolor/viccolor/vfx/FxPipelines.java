// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

final class FxPipelines {
    static final RenderType COLOR = create(false);
    static final RenderType LIGHT = create(true);
    static final RenderPipeline STAGE = stage(false);
    static final RenderPipeline STAGE_LIGHT = stage(true);

    private FxPipelines() {}

    static void bootstrap() { /* Trigger registration during client initialization. */ }

    private static RenderPipeline stage(boolean additive) {
        var pipeline = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("viccolor", additive ? "pipeline/stage_light" : "pipeline/stage"))
                .withCull(false);
        if (additive) pipeline.withColorTargetState(new ColorTargetState(
                new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE)));
        return RenderPipelines.register(pipeline.build());
    }

    private static RenderType create(boolean additive) {
        String name = additive ? "vfx_light" : "vfx_color";
        // SRC_ALPHA retains texture edges and fade. Preserve the destination alpha for post-processing.
        BlendFunction blend = additive
                ? new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ZERO, DestFactor.ONE)
                : BlendFunction.TRANSLUCENT;
        RenderPipeline pipeline = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("viccolor", "pipeline/" + name))
                .withVertexShader("core/position_tex_color")
                .withFragmentShader("core/position_tex_color")
                .withSampler("Sampler0")
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                .withCull(false)
                .withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
                .withColorTargetState(new ColorTargetState(blend))
                .build());
        assignIris(pipeline);
        var setup = RenderSetup.builder(pipeline).withTexture("Sampler0", FxAtlas.ID);
        if (!additive) setup.sortOnUpload();
        return RenderType.create("viccolor_" + name, setup.createRenderSetup());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void assignIris(RenderPipeline pipeline) {
        if (!FabricLoader.getInstance().isModLoaded("iris")) return;
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Class<?> program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            api.getMethod("assignPipeline", RenderPipeline.class, program)
                    .invoke(api.getMethod("getInstance").invoke(null), pipeline, Enum.valueOf((Class) program, "TEXTURED"));
        } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError unavailable) {
            LogUtils.getLogger().warn("VicColor could not register VFX with Iris ({})", unavailable.toString());
        }
    }
}
