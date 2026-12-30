// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;

public final class VicParticleTextRasterizer {

    private static final Logger LOGGER = LogUtils.getLogger();

    private VicParticleTextRasterizer() {}

    public static List<VicParticleTextSample> rasterize(
            String text,
            String fontId,
            double glyphScale,
            int pixelStep,
            double charSpacing,
            double lineSpacing) {
        VicParticleFontPaths.ensureFontsDirectory();
        if (fontId == null
                || fontId.isBlank()
                || VicParticleFontPaths.DEFAULT_FONT_ID.equalsIgnoreCase(fontId)) {
            return finish(
                    VicParticleVanillaFontRasterizer.rasterize(
                            text, glyphScale, pixelStep, charSpacing, lineSpacing));
        }

        Path custom = VicParticleFontPaths.resolveFontFile(fontId);
        if (custom != null && java.nio.file.Files.isRegularFile(custom)) {
            List<VicParticleTextSample> ttf =
                    VicParticleTtfFontRasterizer.rasterize(
                            custom, text, glyphScale, pixelStep, charSpacing, lineSpacing);
            if (!ttf.isEmpty()) {
                return finish(ttf);
            }
            LOGGER.warn(
                    "VicColor text: TTF '{}' produced no pixels, falling back to default",
                    "local asset");
        } else {
            LOGGER.warn(
                    "VicColor text: font '{}' not found under config/viccolor/fonts/, using default",
                    fontId);
        }
        VicParticleDiagnostics.report("font_fallback", fontId, "config/viccolor/fonts/");
        return finish(
                VicParticleVanillaFontRasterizer.rasterize(
                        text, glyphScale, pixelStep, charSpacing, lineSpacing));
    }

    private static List<VicParticleTextSample> finish(List<VicParticleTextSample> samples) {
        VicParticlePivotUtil.recenterTextSamples(samples);
        return samples;
    }
}
