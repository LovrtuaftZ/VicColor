// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;

/** 使用 config 目录下的 TTF/OTF 栅格化文字。 */
final class VicParticleTtfFontRasterizer {

    private static final Logger LOGGER = LogUtils.getLogger();

    private VicParticleTtfFontRasterizer() {}

    static List<VicParticleTextSample> rasterize(
            Path fontFile,
            String text,
            double glyphScale,
            int pixelStep,
            double charSpacing,
            double lineSpacing) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }

        VicParticleTtfAtlas atlas = VicParticleTtfAtlas.get(fontFile);
        if (atlas == null) {
            return List.of();
        }

        int step = Math.max(1, Math.min(8, pixelStep));
        double scale = glyphScale <= 0d ? VicParticleCommandDefaults.GLYPH_SCALE : glyphScale;
        double extraChar = Math.max(0d, charSpacing);
        double lineMul = lineSpacing <= 0d ? 1d : lineSpacing;
        int lineHeight = atlas.lineHeight();

        List<VicParticleTextMarkup.StyledLine> lines = VicParticleTextMarkup.parse(text);
        List<VicParticleTextSample> out = new ArrayList<>(Math.max(32, text.length() * 24));
        int sampleIndex = 0;

        for (int line = 0; line < lines.size(); line++) {
            VicParticleTextMarkup.StyledLine lineText = lines.get(line);
            double cursorX = 0d;
            double baseY = -line * lineHeight * lineMul;

            for (VicParticleTextMarkup.StyledRun run : lineText.runs()) {
                String lineTextValue = run.text();
                int offset = 0;
                while (offset < lineTextValue.length()) {
                    int cp = lineTextValue.codePointAt(offset);
                    offset += Character.charCount(cp);

                    if (cp == '\r') {
                        continue;
                    }

                    if (cp == ' ') {
                        cursorX += atlas.spaceAdvance() + extraChar;
                        continue;
                    }

                    VicParticleFontGlyph glyph = atlas.glyph(cp);
                    if (glyph == null) {
                        continue;
                    }

                    int maxPx = Math.max(0, glyph.pixelWidth());
                    int maxPy = glyph.pixelHeight();
                    double italicShiftFactor = run.italic() ? 0.25d : 0d;
                    for (int py = 0; py < maxPy; py += step) {
                        double italicShift = (maxPy - 1 - py) * italicShiftFactor;
                        for (int px = 0; px < maxPx; px += step) {
                            if (!glyph.isSolid(px, py)) {
                                continue;
                            }
                            double localX = cursorX + px + italicShift;
                            double localY = baseY - py;
                            out.add(
                                    new VicParticleTextSample(
                                            localX * scale, localY * scale, 0d, sampleIndex, sampleIndex, 0d));
                            sampleIndex++;
                            if (run.bold()) {
                                out.add(
                                        new VicParticleTextSample(
                                                (localX + 1d) * scale,
                                                localY * scale,
                                                0d,
                                                sampleIndex,
                                                sampleIndex,
                                                0d));
                                sampleIndex++;
                            }
                        }
                    }

                    if (run.underline()) {
                        int lineY = Math.max(0, maxPy - 2);
                        double decoratedY = (baseY - lineY) * scale;
                        int thickness = run.bold() ? 2 : 1;
                        for (int t = 0; t < thickness; t++) {
                            double y = decoratedY - t * scale;
                            for (int px = 0; px < maxPx; px += step) {
                                double italicShift = (maxPy - 1 - lineY) * italicShiftFactor;
                                double localX = cursorX + px + italicShift;
                                out.add(
                                        new VicParticleTextSample(
                                                localX * scale,
                                                y,
                                                0d,
                                                sampleIndex,
                                                sampleIndex,
                                                0d));
                                sampleIndex++;
                            }
                        }
                    }
                    if (run.strikethrough()) {
                        int lineY = Math.max(0, maxPy / 2);
                        double decoratedY = (baseY - lineY) * scale;
                        int thickness = run.bold() ? 2 : 1;
                        for (int t = 0; t < thickness; t++) {
                            double y = decoratedY - t * scale;
                            for (int px = 0; px < maxPx; px += step) {
                                double italicShift = (maxPy - 1 - lineY) * italicShiftFactor;
                                double localX = cursorX + px + italicShift;
                                out.add(
                                        new VicParticleTextSample(
                                                localX * scale,
                                                y,
                                                0d,
                                                sampleIndex,
                                                sampleIndex,
                                                0d));
                                sampleIndex++;
                            }
                        }
                    }

                    cursorX += glyph.advance() + extraChar;
                }
            }
        }

        if (out.isEmpty()) {
            LOGGER.warn("VicColor text: no TTF glyph pixels for '{}'", text);
            return out;
        }

        finalizeSamples(out);
        return out;
    }

    private static void finalizeSamples(List<VicParticleTextSample> samples) {
        double pathDenom = Math.max(1, samples.size() - 1);
        for (int i = 0; i < samples.size(); i++) {
            VicParticleTextSample s = samples.get(i);
            samples.set(
                    i,
                    new VicParticleTextSample(
                            s.localX(), s.localY(), s.localZ(), i, i, i / pathDenom));
        }
    }
}
