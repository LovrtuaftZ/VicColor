// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;

/** 客户端文字粒子预热：避免首次显示时的字体/栅格化卡顿。 */
public final class VicParticleTextWarmup {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean warmed;

    private VicParticleTextWarmup() {}

    public static void warmupIfNeeded() {
        if (warmed) {
            return;
        }
        warmed = true;
        try {
            VicParticleAsciiAtlas.isReady();
            VicParticleUnihexAtlas.isReady();
            VicParticleTextRasterizer.rasterize(
                    "VicColor",
                    VicParticleFontPaths.DEFAULT_FONT_ID,
                    VicParticleCommandDefaults.GLYPH_SCALE,
                    VicParticleCommandDefaults.PIXEL_STEP,
                    VicParticleCommandDefaults.CHAR_SPACING,
                    VicParticleCommandDefaults.LINE_SPACING);
            for (String fontId : VicParticleFontPaths.scanFontIds()) {
                if (VicParticleFontPaths.DEFAULT_FONT_ID.equalsIgnoreCase(fontId)) {
                    continue;
                }
                Path fontFile = VicParticleFontPaths.resolveFontFile(fontId);
                if (fontFile != null) {
                    VicParticleTtfAtlas.get(fontFile);
                    VicParticleTextRasterizer.rasterize(
                            "A",
                            fontId,
                            VicParticleCommandDefaults.GLYPH_SCALE,
                            VicParticleCommandDefaults.PIXEL_STEP,
                            VicParticleCommandDefaults.CHAR_SPACING,
                            VicParticleCommandDefaults.LINE_SPACING);
                }
            }
            LOGGER.info("VicColor text warmup complete");
        } catch (Exception e) {
            LOGGER.warn("VicColor text warmup failed", e);
            warmed = false;
        }
    }
}
