package com.viccolor.viccolor.vicparticle;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.fml.loading.FMLPaths;

/** 自定义字体目录：{@code config/viccolor/fonts/}（TTF/OTF）。 */
public final class VicParticleFontPaths {

    public static final String DEFAULT_FONT_ID = "default";

    private VicParticleFontPaths() {}

    public static Path fontsDirectory() {
        return FMLPaths.CONFIGDIR.get().resolve("viccolor").resolve("fonts");
    }

    /** 确保字体目录存在（首次使用时创建）。 */
    public static void ensureFontsDirectory() {
        try {
            Files.createDirectories(fontsDirectory());
        } catch (Exception ignored) {
            // 目录创建失败时仍可使用 default 字体
        }
    }

    /** 从 font 参数提取文件名（去掉路径与扩展名）。 */
    public static String normalizeStem(String fontId) {
        if (fontId == null || fontId.isBlank()) {
            return "";
        }
        String name = fontId.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".ttf")) {
            return name.substring(0, name.length() - 4);
        }
        if (lower.endsWith(".otf")) {
            return name.substring(0, name.length() - 4);
        }
        return name;
    }

    /**
     * 解析 config 目录下的字体文件。支持 {@code PinyonScript-Regular} 或
     * {@code PinyonScript-Regular.ttf} 两种写法。
     */
    public static Path resolveFontFile(String fontId) {
        if (fontId == null || fontId.isBlank() || DEFAULT_FONT_ID.equalsIgnoreCase(fontId)) {
            return null;
        }
        String rawName = fontId.replace('\\', '/');
        int slash = rawName.lastIndexOf('/');
        if (slash >= 0) {
            rawName = rawName.substring(slash + 1);
        }
        Path dir = fontsDirectory();

        Path direct = dir.resolve(rawName);
        if (Files.isRegularFile(direct)) {
            return direct;
        }

        String stem = normalizeStem(fontId);
        if (!stem.isEmpty()) {
            Path ttf = dir.resolve(stem + ".ttf");
            if (Files.isRegularFile(ttf)) {
                return ttf;
            }
            Path otf = dir.resolve(stem + ".otf");
            if (Files.isRegularFile(otf)) {
                return otf;
            }
        }
        return null;
    }
}
