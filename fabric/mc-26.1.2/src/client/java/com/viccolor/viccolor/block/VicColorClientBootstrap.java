package com.viccolor.viccolor.block;

import com.viccolor.viccolor.block.chroma.ChromaBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.TheEndPortalRenderer;

public final class VicColorClientBootstrap {

    private VicColorClientBootstrap() {}

    public static void registerBlockEntityRenderers() {
        BlockEntityRenderers.register(
                VicColorBlocks.DECORATIVE_END_GATEWAY_BE, context -> new TheEndPortalRenderer());
        BlockEntityRenderers.register(VicColorBlocks.CHROMA_BLOCK_BE, ChromaBlockRenderer::new);
    }
}
