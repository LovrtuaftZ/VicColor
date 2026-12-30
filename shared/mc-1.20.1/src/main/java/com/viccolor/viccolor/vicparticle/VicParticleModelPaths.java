// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.nio.file.Files;
import java.nio.file.Path;
import com.viccolor.viccolor.platform.VicColorPaths;

/** 网格模型目录：{@code config/viccolor/models/}（OBJ 等，游戏内采样为粒子）。 */
public final class VicParticleModelPaths {

    private VicParticleModelPaths() {}

    public static Path modelsDirectory() {
        return VicColorPaths.configDir().resolve("models");
    }

    public static void ensureModelsDirectory() {
        try {
            Files.createDirectories(modelsDirectory());
        } catch (Exception ignored) {
            // 目录创建失败时由加载器报错
        }
    }

    public static String normalizeStem(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            return "";
        }
        String name = modelId.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".obj")) {
            return name.substring(0, name.length() - 4);
        }
        if (lower.endsWith(".fbx")) {
            return name.substring(0, name.length() - 4);
        }
        return name;
    }

    public static Path resolveModelFile(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            return null;
        }
        String raw = modelId.replace('\\', '/');
        int slash = raw.lastIndexOf('/');
        if (slash >= 0) {
            raw = raw.substring(slash + 1);
        }
        Path dir = modelsDirectory();

        Path direct = dir.resolve(raw);
        if (Files.isRegularFile(direct)) {
            return direct;
        }

        String stem = normalizeStem(modelId);
        if (!stem.isEmpty()) {
            for (String ext : new String[] {".obj", ".fbx"}) {
                Path candidate = dir.resolve(stem + ext);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }
}
