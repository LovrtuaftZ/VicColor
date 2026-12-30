// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FastBufferedInputStream;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;

/**
 * 加载原版 {@code minecraft:font/include/unifont.json}（unihex / unifont.zip），
 * 覆盖中文、日文、韩文等 CJK 与大量 Unicode 字符。
 */
final class VicParticleUnihexAtlas {

    static final int GLYPH_HEIGHT = 16;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Identifier FONT_UNIFONT =
            Identifier.fromNamespaceAndPath("minecraft", "font/include/unifont.json");

    private static Int2ObjectMap<VicParticleFontGlyph.Unihex> glyphs = new Int2ObjectOpenHashMap<>();
    private static boolean loaded;
    private static boolean loadFailed;

    private VicParticleUnihexAtlas() {}

    private record SizeOverride(int from, int to, int left, int right) {}

    static boolean isReady() {
        ensureLoaded();
        return loaded && !glyphs.isEmpty();
    }

    static boolean contains(int codePoint) {
        ensureLoaded();
        return glyphs.containsKey(codePoint);
    }

    static VicParticleFontGlyph.Unihex getGlyph(int codePoint) {
        ensureLoaded();
        VicParticleFontGlyph.Unihex g = glyphs.get(codePoint);
        if (g != null) {
            return g;
        }
        VicParticleFontGlyph.Unihex fallback = glyphs.get('?');
        if (fallback != null) {
            return fallback;
        }
        return glyphs.isEmpty() ? null : glyphs.values().iterator().next();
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
                            .getResource(FONT_UNIFONT)
                            .orElse(null);
            if (resource == null) {
                LOGGER.error("VicColor text: missing {}", FONT_UNIFONT);
                loadFailed = true;
                return;
            }
            JsonObject root;
            try (InputStreamReader reader =
                    new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                root = GsonHelper.parse(reader);
            }
            if (!loadUnihexProvider(root)) {
                loadFailed = true;
            }
        } catch (Exception e) {
            LOGGER.error("VicColor text: failed to load unihex atlas", e);
            loadFailed = true;
        }
    }

    private static boolean loadUnihexProvider(JsonObject root) throws Exception {
        JsonArray providers = GsonHelper.getAsJsonArray(root, "providers", null);
        if (providers == null) {
            return false;
        }
        for (JsonElement element : providers) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject provider = element.getAsJsonObject();
            if (!"unihex".equals(GsonHelper.getAsString(provider, "type", ""))) {
                continue;
            }
            String hexFilePath = GsonHelper.getAsString(provider, "hex_file", "");
            Identifier hexFile = parseResourceLocation(hexFilePath);
            JsonArray overrides = GsonHelper.getAsJsonArray(provider, "size_overrides", new JsonArray());
            return loadHexZip(hexFile, overrides);
        }
        LOGGER.error("VicColor text: unihex provider not found in {}", FONT_UNIFONT);
        return false;
    }

    private static boolean loadHexZip(Identifier hexFile, JsonArray overrides) throws Exception {
        Resource zipRes =
                Minecraft.getInstance()
                        .getResourceManager()
                        .getResource(hexFile)
                        .orElse(null);
        if (zipRes == null) {
            LOGGER.error("VicColor text: missing unihex zip {}", hexFile);
            return false;
        }

        List<SizeOverride> sizeOverrides = parseOverrides(overrides);

        Int2ObjectMap<VicParticleUnihexReader.HexLineData> raw = new Int2ObjectOpenHashMap<>();

        try (InputStream in = zipRes.open();
                ZipInputStream zip = new ZipInputStream(in)) {
            java.util.zip.ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().endsWith(".hex")) {
                    VicParticleUnihexReader.readFromStream(
                            new FastBufferedInputStream(zip),
                            (cp, data) -> raw.put(cp, data));
                }
            }
        }

        glyphs.clear();
        for (var entry : raw.int2ObjectEntrySet()) {
            int cp = entry.getIntKey();
            VicParticleUnihexReader.HexLineData data = entry.getValue();
            int left;
            int right;
            SizeOverride override = findOverride(cp, sizeOverrides);
            if (override != null) {
                left = override.left;
                right = override.right;
            } else {
                int packed = data.calculateWidth();
                left = VicParticleUnihexReader.left(packed);
                right = VicParticleUnihexReader.right(packed);
            }
            int[] lines = new int[GLYPH_HEIGHT];
            for (int py = 0; py < GLYPH_HEIGHT; py++) {
                lines[py] = data.line(py);
            }
            glyphs.put(cp, new VicParticleFontGlyph.Unihex(lines, left, right));
        }

        LOGGER.info("VicColor text: loaded unihex {} ({} glyphs)", hexFile, glyphs.size());
        return !glyphs.isEmpty();
    }

    private static List<SizeOverride> parseOverrides(JsonArray overrides) {
        List<SizeOverride> list = new ArrayList<>();
        for (JsonElement el : overrides) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject o = el.getAsJsonObject();
            int from = parseCodepoint(GsonHelper.getAsString(o, "from", ""));
            int to = parseCodepoint(GsonHelper.getAsString(o, "to", ""));
            int left = GsonHelper.getAsInt(o, "left", 0);
            int right = GsonHelper.getAsInt(o, "right", 15);
            if (from > 0 && to >= from) {
                list.add(new SizeOverride(from, to, left, right));
            }
        }
        return list;
    }

    private static SizeOverride findOverride(int cp, List<SizeOverride> overrides) {
        for (SizeOverride o : overrides) {
            if (cp >= o.from && cp <= o.to) {
                return o;
            }
        }
        return null;
    }

    private static Identifier parseResourceLocation(String value) {
        int separator = value.indexOf(':');
        if (separator >= 0) {
            return Identifier.fromNamespaceAndPath(value.substring(0, separator), value.substring(separator + 1));
        }
        return Identifier.fromNamespaceAndPath("minecraft", value);
    }

    private static int parseCodepoint(String s) {
        if (s == null || s.isEmpty()) {
            return 0;
        }
        return s.codePointAt(0);
    }
}
