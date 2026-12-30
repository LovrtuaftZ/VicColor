// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.nio.file.Files;
import java.nio.file.Path;
import com.viccolor.viccolor.platform.VicColorPaths;

/** 点云文件目录：{@code config/viccolor/pointclouds/}（PLY / XYZ / CSV）。 */
public final class VicParticlePointcloudPaths {

    private VicParticlePointcloudPaths() {}

    public static Path pointcloudsDirectory() {
        return VicColorPaths.configDir().resolve("pointclouds");
    }

    /** 兼容旧版放在 {@code models/} 下的点云文件。 */
    public static Path legacyModelsDirectory() {
        return VicColorPaths.configDir().resolve("models");
    }

    public static void ensurePointcloudsDirectory() {
        try {
            Files.createDirectories(pointcloudsDirectory());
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
        if (lower.endsWith(".ply")) {
            return name.substring(0, name.length() - 4);
        }
        if (lower.endsWith(".xyz")) {
            return name.substring(0, name.length() - 4);
        }
        if (lower.endsWith(".csv")) {
            return name.substring(0, name.length() - 4);
        }
        return name;
    }

    public static Path resolvePointcloudFile(String fileId) {
        if (fileId == null || fileId.isBlank()) {
            return null;
        }
        Path found = resolveInDirectory(pointcloudsDirectory(), fileId);
        if (found != null) {
            return found;
        }
        return resolveInDirectory(legacyModelsDirectory(), fileId);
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
            for (String ext : new String[] {".ply", ".xyz", ".csv"}) {
                Path candidate = dir.resolve(stem + ext);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }
}
