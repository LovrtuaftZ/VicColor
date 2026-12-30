// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import org.slf4j.Logger;

/** 使用原版 ascii 位图 + unihex（unifont）栅格化文字。 */
final class VicParticleVanillaFontRasterizer {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** 与 unihex 对齐的 em 字框高度（像素）；ASCII 8px 会按 2× 缩放至此框。 */
    private static final int EM_HEIGHT = VicParticleUnihexAtlas.GLYPH_HEIGHT;
    /** 空格在 em 坐标系中的默认字宽（半角）。 */
    private static final double SPACE_ADVANCE_EM = EM_HEIGHT * 0.5;
    /** 半角字符（英文等）之后的字间距倍率。 */
    private static final double HALF_WIDTH_TRAILING_SPACING = 0.5;

    private VicParticleVanillaFontRasterizer() {}

    static List<VicParticleTextSample> rasterize(
            String text,
            double glyphScale,
            int pixelStep,
            double charSpacing,
            double lineSpacing) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        if (!VicParticleAsciiAtlas.isReady() && !VicParticleUnihexAtlas.isReady()) {
            LOGGER.error("VicColor text: no font atlas loaded");
            return List.of();
        }

        int step = Math.max(1, Math.min(8, pixelStep));
        double scale = glyphScale <= 0d ? VicParticleCommandDefaults.GLYPH_SCALE : glyphScale;
        double extraChar = Math.max(0d, charSpacing);
        double lineMul = lineSpacing <= 0d ? 1d : lineSpacing;

        Font font = Minecraft.getInstance().font;
        int lineHeight = Math.max(font.lineHeight, EM_HEIGHT);
        List<VicParticleTextMarkup.StyledLine> lines = VicParticleTextMarkup.parse(text);
        List<VicParticleTextSample> out = new ArrayList<>(Math.max(32, text.length() * 24));
        int sampleIndex = 0;

        for (int line = 0; line < lines.size(); line++) {
            VicParticleTextMarkup.StyledLine lineText = lines.get(line);
            double cursorX = 0d;
            double baseY = -line * lineHeight * lineMul;
            boolean prevHalfWidth = false;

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
                        double spaceStep = SPACE_ADVANCE_EM + extraChar;
                        if (prevHalfWidth) {
                            spaceStep *= HALF_WIDTH_TRAILING_SPACING;
                        }
                        cursorX += spaceStep;
                        prevHalfWidth = true;
                        continue;
                    }

                    VicParticleFontGlyph glyph = VicParticleFontGlyphs.resolve(cp);
                    if (glyph == null) {
                        continue;
                    }

                    double em = glyph.emPixelScale();
                    double yOffset = glyph.emVerticalOffset();
                    int maxPx = Math.max(1, glyph.pixelWidth());
                    int maxPy = glyph.pixelHeight();
                    double italicShiftFactor = run.italic() ? 0.25d : 0d;
                    for (int py = 0; py < maxPy; py += step) {
                        double italicShift = (maxPy - 1 - py) * italicShiftFactor * em;
                        for (int px = 0; px < maxPx; px += step) {
                            if (!glyph.isSolid(px, py)) {
                                continue;
                            }
                            double localX = cursorX + px * em + italicShift;
                            double localY = baseY - (yOffset + py * em);
                            out.add(
                                    new VicParticleTextSample(
                                            localX * scale, localY * scale, 0d, sampleIndex, sampleIndex, 0d));
                            sampleIndex++;
                            if (run.bold()) {
                                out.add(
                                        new VicParticleTextSample(
                                                (localX + em) * scale,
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
                        double lineLocalY = baseY - (yOffset + lineY * em);
                        int thickness = run.bold() ? 2 : 1;
                        for (int t = 0; t < thickness; t++) {
                            double decoratedY = lineLocalY - t * em;
                            for (int px = 0; px < maxPx; px += step) {
                                double italicShift = (maxPy - 1 - lineY) * italicShiftFactor * em;
                                double localX = cursorX + px * em + italicShift;
                                out.add(
                                        new VicParticleTextSample(
                                                localX * scale,
                                                decoratedY * scale,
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
                        double lineLocalY = baseY - (yOffset + lineY * em);
                        int thickness = run.bold() ? 2 : 1;
                        for (int t = 0; t < thickness; t++) {
                            double decoratedY = lineLocalY - t * em;
                            for (int px = 0; px < maxPx; px += step) {
                                double italicShift = (maxPy - 1 - lineY) * italicShiftFactor * em;
                                double localX = cursorX + px * em + italicShift;
                                out.add(
                                        new VicParticleTextSample(
                                                localX * scale,
                                                decoratedY * scale,
                                                0d,
                                                sampleIndex,
                                                sampleIndex,
                                                0d));
                                sampleIndex++;
                            }
                        }
                    }

                    boolean halfWidth = glyph instanceof VicParticleFontGlyph.Ascii;
                    double advanceStep = glyph.advance() * em + extraChar;
                    if (halfWidth) {
                        advanceStep *= HALF_WIDTH_TRAILING_SPACING;
                    }
                    cursorX += advanceStep;
                    prevHalfWidth = halfWidth;
                }
            }
        }

        if (out.isEmpty()) {
            LOGGER.warn("VicColor text: no glyph pixels rasterized for '{}'", text);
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
