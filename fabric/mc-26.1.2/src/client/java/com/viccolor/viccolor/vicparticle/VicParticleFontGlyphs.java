// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;


/** 解析 {@code default} 字体：优先 ascii 位图，其次 unihex（中文等）。 */
final class VicParticleFontGlyphs {

    private VicParticleFontGlyphs() {}

    static VicParticleFontGlyph resolve(int codePoint) {
        if (VicParticleAsciiAtlas.contains(codePoint)) {
            return new VicParticleFontGlyph.Ascii(VicParticleAsciiAtlas.getGlyph(codePoint));
        }
        if (VicParticleUnihexAtlas.contains(codePoint)) {
            return VicParticleUnihexAtlas.getGlyph(codePoint);
        }
        VicParticleFontGlyph.Unihex unihexQ = VicParticleUnihexAtlas.getGlyph('?');
        if (unihexQ != null) {
            return unihexQ;
        }
        return new VicParticleFontGlyph.Ascii(VicParticleAsciiAtlas.getGlyph('?'));
    }
}
