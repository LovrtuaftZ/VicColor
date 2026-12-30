// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.nio.file.Files;
import java.nio.file.Path;
import com.viccolor.viccolor.platform.VicColorPaths;

/** 图像文件目录：{@code config/viccolor/images/}（PNG / JPG / JPEG / GIF / BMP / WEBP）。 */
public final class VicParticleImagePaths {

    private static final String[] IMAGE_EXTENSIONS = {
        ".png", ".jpg", ".jpeg", ".gif", ".bmp", ".webp"
    };

    private VicParticleImagePaths() {}

    public static Path imagesDirectory() {
        return VicColorPaths.configDir().resolve("images");
    }

    public static void ensureImagesDirectory() {
        try {
            Files.createDirectories(imagesDirectory());
        } catch (Exception ignored) {
            // 目录创建失败时由加载器报错
        }
    }

    public static String normalizeStem(String fileId) {
        if (fileId == null || fileId.isBlank()) {
            return "";
        }
        String name = fileId.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        for (String ext : IMAGE_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return name.substring(0, name.length() - ext.length());
            }
        }
        return name;
    }

    public static Path resolveImageFile(String fileId) {
        if (fileId == null || fileId.isBlank()) {
            return null;
        }
        return resolveInDirectory(imagesDirectory(), fileId);
    }

    private static Path resolveInDirectory(Path dir, String fileId) {
        String raw = fileId.replace('\\', '/');
        int slash = raw.lastIndexOf('/');
        if (slash >= 0) {
            raw = raw.substring(slash + 1);
        }
        Path direct = dir.resolve(raw);
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        String stem = normalizeStem(fileId);
        if (!stem.isEmpty()) {
            for (String ext : IMAGE_EXTENSIONS) {
                Path candidate = dir.resolve(stem + ext);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }
}
