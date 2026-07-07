package com.viccolor.viccolor.vicparticle;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 解析 {@code default} 字体：优先 ascii 位图，其次 unihex（中文等）。 */
@OnlyIn(Dist.CLIENT)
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
