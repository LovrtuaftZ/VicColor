// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

/** 向 Iris 注册色度块 {@link RenderPipeline}，映射到 BASIC 着色器（Complementary 等光影包）。 */
final class ChromaBlockIrisPipelineCompat {

    private static final Logger LOGGER = LogUtils.getLogger();

    private ChromaBlockIrisPipelineCompat() {}

    static void register(RenderPipeline pipeline) {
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
            LOGGER.debug("VicColor: Iris assignPipeline(chroma_solid -> BASIC)");
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("VicColor: Iris assignPipeline for chroma block failed ({})", exception.toString());
        }
    }
}
