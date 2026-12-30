// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;

/**
 * 按原版 {@code minecraft:font/include/default.json} 中 ascii 位图定义的 codepoint 网格加载字帖，
 * 与 {@link net.minecraft.client.gui.font.providers.BitmapProvider} 一致。
 */
final class VicParticleAsciiAtlas {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation FONT_INCLUDE =
            new ResourceLocation("minecraft", "font/include/default.json");

    private static NativeImage image;
    private static Int2ObjectMap<GlyphCell> glyphs = new Int2ObjectOpenHashMap<>();
    private static float heightScale = 1f;
    private static boolean loaded;
    private static boolean loadFailed;

    private VicParticleAsciiAtlas() {}

    record GlyphCell(int offsetX, int offsetY, int cellW, int cellH, int pixelWidth, float advance) {}

    static boolean isReady() {
        ensureLoaded();
        return loaded && image != null;
    }

    static boolean contains(int codePoint) {
        ensureLoaded();
        return glyphs.containsKey(codePoint);
    }

    static GlyphCell getGlyph(int codePoint) {
        ensureLoaded();
        GlyphCell cell = glyphs.get(codePoint);
        if (cell != null) {
            return cell;
        }
        return glyphs.get('?');
    }

    static boolean isSolid(int texX, int texY) {
        if (image == null) {
            return false;
        }
        if (texX < 0 || texY < 0 || texX >= image.getWidth() || texY >= image.getHeight()) {
            return false;
        }
        return image.getLuminanceOrAlpha(texX, texY) != 0;
    }

    private static void ensureLoaded() {
        if (loaded || loadFailed) {
            return;
        }
        loaded = true;
        try {
            Resource resource =
                    Minecraft.getInstance()
                            .getResourceManager()
                            .getResource(FONT_INCLUDE)
                            .orElse(null);
            if (resource == null) {
                LOGGER.error("VicColor text: missing font definition {}", FONT_INCLUDE);
                loadFailed = true;
                return;
            }
            JsonObject root;
            try (InputStreamReader reader =
                    new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                root = GsonHelper.parse(reader);
            }
            if (!loadAsciiProvider(root)) {
                loadFailed = true;
            }
        } catch (Exception e) {
            LOGGER.error("VicColor text: failed to load ascii atlas", e);
            loadFailed = true;
        }
    }

    private static boolean loadAsciiProvider(JsonObject root) throws Exception {
        JsonArray providers = GsonHelper.getAsJsonArray(root, "providers", null);
        if (providers == null) {
            return false;
        }
        for (JsonElement element : providers) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject provider = element.getAsJsonObject();
            if (!"bitmap".equals(GsonHelper.getAsString(provider, "type", ""))) {
                continue;
            }
            String file = GsonHelper.getAsString(provider, "file", "");
            if (!file.contains("ascii.png")) {
                continue;
            }
            int height = GsonHelper.getAsInt(provider, "height", 8);
            JsonArray rows = GsonHelper.getAsJsonArray(provider, "chars");
            return loadBitmap(file, height, rows);
        }
        LOGGER.error("VicColor text: ascii bitmap provider not found in {}", FONT_INCLUDE);
        return false;
    }

    private static boolean loadBitmap(String file, int height, JsonArray rows) throws Exception {
        ResourceLocation textureId = textureIdFromBitmapFile(file);
        Resource textureRes =
                Minecraft.getInstance()
                        .getResourceManager()
                        .getResource(textureId)
                        .orElse(null);
        if (textureRes == null) {
            LOGGER.error("VicColor text: missing texture {}", textureId);
            return false;
        }
        try (InputStream in = textureRes.open()) {
            image = NativeImage.read(NativeImage.Format.RGBA, in);
        }

        int gridCols = 0;
        for (JsonElement rowEl : rows) {
            String row = rowEl.getAsString();
            gridCols = Math.max(gridCols, row.codePointCount(0, row.length()));
        }
        if (gridCols == 0 || rows.size() == 0) {
            return false;
        }

        int cellW = image.getWidth() / gridCols;
        int cellH = image.getHeight() / rows.size();
        heightScale = (float) height / (float) cellH;
        glyphs.clear();

        for (int row = 0; row < rows.size(); row++) {
            String line = rows.get(row).getAsString();
            int col = 0;
            for (int i = 0; i < line.length(); ) {
                int cp = line.codePointAt(i);
                i += Character.charCount(cp);
                if (cp == 0 || col >= gridCols) {
                    col++;
                    continue;
                }
                int offsetX = col * cellW;
                int offsetY = row * cellH;
                int pixelWidth = measureGlyphWidth(offsetX, offsetY, cellW, cellH);
                float advance = (float) ((int) (0.5D + pixelWidth * heightScale) + 1);
                glyphs.put(
                        cp,
                        new GlyphCell(offsetX, offsetY, cellW, cellH, pixelWidth, advance));
                col++;
            }
        }
        LOGGER.info(
                "VicColor text: loaded ascii atlas {} ({}x{}, {} glyphs)",
                textureId,
                image.getWidth(),
                image.getHeight(),
                glyphs.size());
        return true;
    }

    private static ResourceLocation textureIdFromBitmapFile(String file) {
        int colon = file.indexOf(':');
        String namespace = colon >= 0 ? file.substring(0, colon) : "minecraft";
        String path = colon >= 0 ? file.substring(colon + 1) : file;
        return new ResourceLocation(namespace, "textures/" + path);
    }

    /** 与 {@link net.minecraft.client.gui.font.providers.BitmapProvider.Definition#getActualGlyphWidth} 一致。 */
    private static int measureGlyphWidth(int offsetX, int offsetY, int cellW, int cellH) {
        for (int px = cellW - 1; px >= 0; px--) {
            for (int py = 0; py < cellH; py++) {
                if (isSolid(offsetX + px, offsetY + py)) {
                    return px + 1;
                }
            }
        }
        return 0;
    }
}
