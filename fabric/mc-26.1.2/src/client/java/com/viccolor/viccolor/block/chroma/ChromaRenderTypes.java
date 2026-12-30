// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.viccolor.viccolor.VicColorFabric;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/**
 * 纯色自发光色度块渲染类型。
 *
 * <p>不使用 {@link net.minecraft.client.renderer.rendertype.RenderTypes#debugQuads()} / DEBUG_FILLED_SNIPPET：
 * 前者 Iris 未映射；后者 {@code writeDepth=false} 会导致穿墙可见后方方块。
 */
public final class ChromaRenderTypes {

    private static final RenderPipeline CHROMA_SOLID_PIPELINE =
            RenderPipelines.register(
                    RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                            .withLocation(
                                    Identifier.fromNamespaceAndPath(
                                            VicColorFabric.MOD_ID, "pipeline/chroma_solid"))
                            .withVertexShader("core/position_color")
                            .withFragmentShader("core/position_color")
                            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
                            .withCull(false)
                            .withDepthStencilState(DepthStencilState.DEFAULT)
                            .build());

    private static final RenderType CHROMA_SOLID =
            RenderType.create(
                    "viccolor_chroma_solid",
                    RenderSetup.builder(CHROMA_SOLID_PIPELINE)
                            .sortOnUpload()
                            .createRenderSetup());

    private ChromaRenderTypes() {}

    /** 客户端初始化时调用，向 Iris 注册 pipeline 映射。 */
    public static void bootstrap() {
        ChromaBlockIrisPipelineCompat.register(CHROMA_SOLID_PIPELINE);
    }

    public static RenderPipeline solidPipeline() {
        return CHROMA_SOLID_PIPELINE;
    }

    public static RenderType solidColor() {
        return CHROMA_SOLID;
    }
}
