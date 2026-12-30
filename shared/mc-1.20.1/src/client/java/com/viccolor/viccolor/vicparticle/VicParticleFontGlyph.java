// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** 单个可栅格化字形（ascii 位图、unihex 或 TTF 栅格）。 */
sealed interface VicParticleFontGlyph
        permits VicParticleFontGlyph.Ascii, VicParticleFontGlyph.Unihex, VicParticleFontGlyph.Ttf {

    int pixelWidth();

    int pixelHeight();

    float advance();

    boolean isSolid(int px, int py);

    /** 将字形像素坐标换算到与 unihex 相同的 {@code GLYPH_HEIGHT} 字框（英文 8px → ×2）。 */
    default double emPixelScale() {
        int h = Math.max(1, pixelHeight());
        return (double) VicParticleUnihexAtlas.GLYPH_HEIGHT / h;
    }

    /** 在 em 字框内与全角字底对齐（半角英文下移，顶对齐改为底对齐）。 */
    default double emVerticalOffset() {
        double em = emPixelScale();
        int h = Math.max(1, pixelHeight());
        return VicParticleUnihexAtlas.GLYPH_HEIGHT - 1 - (h - 1) * em;
    }

    record Ascii(VicParticleAsciiAtlas.GlyphCell cell) implements VicParticleFontGlyph {
        @Override
        public int pixelWidth() {
            return cell.pixelWidth();
        }

        @Override
        public int pixelHeight() {
            return cell.cellH();
        }

        @Override
        public float advance() {
            return cell.advance();
        }

        @Override
        public boolean isSolid(int px, int py) {
            return VicParticleAsciiAtlas.isSolid(cell.offsetX() + px, cell.offsetY() + py);
        }
    }

    record Unihex(int[] lines, int left, int right) implements VicParticleFontGlyph {
        @Override
        public int pixelWidth() {
            return right - left + 1;
        }

        @Override
        public int pixelHeight() {
            return VicParticleUnihexAtlas.GLYPH_HEIGHT;
        }

        @Override
        public float advance() {
            return pixelWidth() / 2f + 1f;
        }

        @Override
        public boolean isSolid(int px, int py) {
            if (py < 0
                    || py >= VicParticleUnihexAtlas.GLYPH_HEIGHT
                    || px < 0
                    || px >= pixelWidth()) {
                return false;
            }
            int bitIndex = 32 - left - 1 - px;
            return ((lines[py] >> bitIndex) & 1) != 0;
        }
    }

    /** 由 config 下 TTF/OTF 栅格化得到的字形。 */
    record Ttf(boolean[] solid, int width, int height, float advance) implements VicParticleFontGlyph {
        @Override
        public int pixelWidth() {
            return width;
        }

        @Override
        public int pixelHeight() {
            return height;
        }

        @Override
        public boolean isSolid(int px, int py) {
            if (px < 0 || py < 0 || px >= width || py >= height) {
                return false;
            }
            return solid[py * width + px];
        }
    }
}
