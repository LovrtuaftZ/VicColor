// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.platform.VicColorPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * 序列目录：{@code config/viccolor/sequences/&lt;sequenceId&gt;/}。
 *
 * <p>每序列一个子目录，内含按文件名排序的 PNG/JPG 帧；可选 {@code sequence.json}。
 */
public final class VicParticleSequencePaths {

    private static final String[] IMAGE_EXTENSIONS = {
        ".png", ".jpg", ".jpeg", ".gif", ".bmp", ".webp"
    };

    public static final String MANIFEST_NAME = "sequence.json";

    private VicParticleSequencePaths() {}

    public static Path sequencesDirectory() {
        return VicColorPaths.configDir().resolve("sequences");
    }

    public static void ensureSequencesDirectory() {
        try {
            Files.createDirectories(sequencesDirectory());
        } catch (Exception ignored) {
            // 目录创建失败时由加载器报错
        }
    }

    /** 规范化序列 id：去掉路径与危险段，仅保留末级名称。 */
    public static String normalizeSequenceId(String sequenceId) {
        if (sequenceId == null || sequenceId.isBlank()) {
            return "";
        }
        String name = sequenceId.replace('\\', '/').trim();
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.contains("..") || name.isBlank()) {
            return "";
        }
        return name;
    }

    public static Path resolveSequenceDirectory(String sequenceId) {
        String id = normalizeSequenceId(sequenceId);
        if (id.isEmpty()) {
            return null;
        }
        Path dir = sequencesDirectory().resolve(id).normalize();
        if (!dir.startsWith(sequencesDirectory().normalize())) {
            return null;
        }
        if (!Files.isDirectory(dir)) {
            return null;
        }
        return dir;
    }

    public static Path resolveManifest(Path sequenceDir) {
        if (sequenceDir == null) {
            return null;
        }
        Path manifest = sequenceDir.resolve(MANIFEST_NAME);
        return Files.isRegularFile(manifest) ? manifest : null;
    }

    /** 扫描 config 下可用的序列目录名（供 Tab 补全）。 */
    public static List<String> listSequenceIds() {
        ensureSequencesDirectory();
        List<String> ids = new ArrayList<>();
        Path root = sequencesDirectory();
        try (Stream<Path> stream = Files.list(root)) {
            stream.filter(Files::isDirectory)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> !name.startsWith("."))
                    .sorted(Comparator.naturalOrder())
                    .forEach(ids::add);
        } catch (IOException ignored) {
            // 扫描失败时仅返回空列表
        }
        return ids;
    }

    /** 按自然序枚举目录内图像帧（忽略 sequence.json）。 */
    public static List<Path> listFrameFiles(Path sequenceDir) {
        List<Path> frames = new ArrayList<>();
        if (sequenceDir == null || !Files.isDirectory(sequenceDir)) {
            return frames;
        }
        try (Stream<Path> stream = Files.list(sequenceDir)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> matchesExtension(path.getFileName().toString()))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .forEach(frames::add);
        } catch (IOException ignored) {
            // 扫描失败时返回已收集项
        }
        return frames;
    }

    private static boolean matchesExtension(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.equals(MANIFEST_NAME)) {
            return false;
        }
        for (String ext : IMAGE_EXTENSIONS) {
            if (lower.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }
}
