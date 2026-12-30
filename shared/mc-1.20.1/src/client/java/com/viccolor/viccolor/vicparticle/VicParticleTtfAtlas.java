// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;

/** 从 {@code config/viccolor/fonts/*.ttf} 加载并栅格化字形。 */
final class VicParticleTtfAtlas {

    /** 栅格化字号（像素）；可通过 glyphScale 在场景中缩放。 */
    static final int FONT_PX = 48;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ConcurrentHashMap<String, CacheEntry> CACHE = new ConcurrentHashMap<>();

    private final Font font;
    private final FontRenderContext frc;
    private final FontMetrics metrics;
    private final int lineHeight;
    private final float spaceAdvance;
    private final Int2ObjectMap<VicParticleFontGlyph.Ttf> glyphs = new Int2ObjectOpenHashMap<>();

    private VicParticleTtfAtlas(Font font, FontRenderContext frc, FontMetrics metrics) {
        this.font = font;
        this.frc = frc;
        this.metrics = metrics;
        this.lineHeight = metrics.getHeight();
        this.spaceAdvance = metrics.charWidth(' ');
    }

    static VicParticleTtfAtlas get(Path fontFile) {
        if (fontFile == null || !Files.isRegularFile(fontFile)) {
            return null;
        }
        String key = fontFile.toAbsolutePath().normalize().toString();
        long mtime;
        try {
            mtime = Files.getLastModifiedTime(fontFile).toMillis();
        } catch (Exception e) {
            LOGGER.error("VicColor text: cannot read font mtime {}", e.getClass().getSimpleName());
            return null;
        }

        CacheEntry cached = CACHE.get(key);
        if (cached != null && cached.mtime == mtime) {
            return cached.atlas;
        }

        try {
            VicParticleTtfAtlas atlas = load(fontFile);
            atlas.warmupCommonGlyphs();
            CACHE.put(key, new CacheEntry(mtime, atlas));
            LOGGER.info("VicColor text: loaded TTF {} ({} px)", "local asset", FONT_PX);
            return atlas;
        } catch (Exception e) {
            LOGGER.error("VicColor text: failed to load TTF {}", e.getClass().getSimpleName());
            return null;
        }
    }

    int lineHeight() {
        return lineHeight;
    }

    float spaceAdvance() {
        return spaceAdvance;
    }

    VicParticleFontGlyph.Ttf glyph(int codePoint) {
        if (codePoint == ' ') {
            return new VicParticleFontGlyph.Ttf(new boolean[0], 0, lineHeight, spaceAdvance);
        }
        return glyphs.computeIfAbsent(codePoint, this::rasterizeGlyph);
    }

    private void warmupCommonGlyphs() {
        for (int cp : WARMUP_CODEPOINTS) {
            glyph(cp);
        }
    }

    private static final int[] WARMUP_CODEPOINTS = buildWarmupCodepoints();

    private static int[] buildWarmupCodepoints() {
        String chars = " ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789，。！？";
        return chars.codePoints().toArray();
    }

    private static VicParticleTtfAtlas load(Path fontFile) throws Exception {
        Font base;
        try (InputStream in = Files.newInputStream(fontFile)) {
            base = Font.createFont(Font.TRUETYPE_FONT, in);
        }
        Font sized = base.deriveFont(Font.PLAIN, (float) FONT_PX);
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = probe.createGraphics();
        try {
            g.setFont(sized);
            FontRenderContext frc = g.getFontRenderContext();
            FontMetrics metrics = g.getFontMetrics();
            return new VicParticleTtfAtlas(sized, frc, metrics);
        } finally {
            g.dispose();
        }
    }

    private VicParticleFontGlyph.Ttf rasterizeGlyph(int codePoint) {
        if (!font.canDisplay(codePoint)) {
            if (codePoint != '?') {
                return glyph('?');
            }
            return new VicParticleFontGlyph.Ttf(new boolean[0], 0, lineHeight, lineHeight * 0.5f);
        }

        String s = new String(Character.toChars(codePoint));
        GlyphVector gv = font.createGlyphVector(frc, s);
        Rectangle2D bounds = gv.getVisualBounds();
        int pad = 2;
        int w = Math.max(1, (int) Math.ceil(bounds.getWidth()) + pad * 2);
        int h = Math.max(1, lineHeight);

        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setComposite(java.awt.AlphaComposite.Clear);
            g.fillRect(0, 0, w, h);
            g.setComposite(java.awt.AlphaComposite.SrcOver);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(font);
            g.setColor(Color.WHITE);
            float drawX = pad - (float) bounds.getX();
            float drawY = metrics.getAscent();
            g.drawGlyphVector(gv, drawX, drawY);
        } finally {
            g.dispose();
        }

        boolean[] solid = new boolean[w * h];
        int solidCount = 0;
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int argb = img.getRGB(px, py);
                if ((argb >>> 24) != 0 && (argb & 0xFFFFFF) != 0) {
                    solid[py * w + px] = true;
                    solidCount++;
                }
            }
        }

        float advance = (float) gv.getGlyphPosition(1).getX();
        if (advance < 1f) {
            advance = metrics.charWidth(codePoint);
        }
        if (advance < 1f) {
            advance = w;
        }

        if (solidCount == 0) {
            return new VicParticleFontGlyph.Ttf(new boolean[0], 0, h, advance);
        }
        return new VicParticleFontGlyph.Ttf(solid, w, h, advance);
    }

    private record CacheEntry(long mtime, VicParticleTtfAtlas atlas) {}
}
