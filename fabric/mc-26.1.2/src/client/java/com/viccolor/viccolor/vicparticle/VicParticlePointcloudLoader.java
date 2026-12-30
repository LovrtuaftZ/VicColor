// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;

/**
 * 从 {@code config/viccolor/pointclouds/} 加载点云（兼容 color_pointcloud_exporter 导出的 PLY / XYZ / CSV）。
 */
public final class VicParticlePointcloudLoader {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_FILE_POINTS = 2_000_000;

    private VicParticlePointcloudLoader() {}

    public static List<VicParticleModelSample> load(
            String fileId, double modelScale, int pointStep, int maxPoints) {
        VicParticlePointcloudPaths.ensurePointcloudsDirectory();
        Path file = VicParticlePointcloudPaths.resolvePointcloudFile(fileId);
        if (file == null) {
            LOGGER.warn(
                    "VicColor pointcloud: file not found for '{}' in {}",
                    fileId,
                    VicParticlePointcloudPaths.pointcloudsDirectory());
            return List.of();
        }

        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        List<VicParticlePointDisplayPostProcess.RawPoint> raw;
        try {
            if (name.endsWith(".ply")) {
                raw = readPly(file);
            } else if (name.endsWith(".xyz")) {
                raw = readXyz(file);
            } else if (name.endsWith(".csv")) {
                raw = readCsv(file);
            } else {
                LOGGER.warn("VicColor pointcloud: unsupported extension {}", "local asset");
                return List.of();
            }
        } catch (Exception ex) {
            LOGGER.warn("VicColor pointcloud: failed to read {}", ex.getClass().getSimpleName());
            return List.of();
        }

        if (raw.isEmpty()) {
            return List.of();
        }

        List<VicParticleModelSample> out =
                VicParticlePointDisplayPostProcess.fromRawPoints(raw, modelScale, pointStep, maxPoints);
        LOGGER.info(
                "VicColor pointcloud: loaded {} from {} (raw {} points, step {}, scale {})",
                out.size(),
                "local asset",
                raw.size(),
                Math.max(1, pointStep),
                modelScale == 0d ? 1d : modelScale);
        return out;
    }

    private static List<VicParticlePointDisplayPostProcess.RawPoint> readPly(Path file) throws Exception {
        List<VicParticlePointDisplayPostProcess.RawPoint> points = new ArrayList<>();
        boolean hasColor = false;
        int vertexCount = 0;
        boolean inHeader = true;

        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (inHeader) {
                    String trimmed = line.trim();
                    if (trimmed.startsWith("element vertex")) {
                        String[] parts = trimmed.split("\\s+");
                        if (parts.length >= 3) {
                            vertexCount = Integer.parseInt(parts[2]);
                        }
                    } else if (trimmed.contains("property uchar red")) {
                        hasColor = true;
                    } else if ("end_header".equals(trimmed)) {
                        inHeader = false;
                    }
                    continue;
                }
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.trim().split("\\s+");
                if (parts.length < 3) {
                    continue;
                }
                double x = Double.parseDouble(parts[0]);
                double y = Double.parseDouble(parts[1]);
                double z = Double.parseDouble(parts[2]);
                float r = 1f;
                float g = 1f;
                float b = 1f;
                float a = 1f;
                if (hasColor && parts.length >= 7) {
                    r = clamp01(Integer.parseInt(parts[3]) / 255f);
                    g = clamp01(Integer.parseInt(parts[4]) / 255f);
                    b = clamp01(Integer.parseInt(parts[5]) / 255f);
                    a = clamp01(Integer.parseInt(parts[6]) / 255f);
                }
                points.add(new VicParticlePointDisplayPostProcess.RawPoint(x, y, z, r, g, b, a));
                if (vertexCount > 0 && points.size() >= vertexCount) {
                    break;
                }
                if (points.size() >= MAX_FILE_POINTS) {
                    break;
                }
            }
        }
        return points;
    }

    private static List<VicParticlePointDisplayPostProcess.RawPoint> readXyz(Path file) throws Exception {
        List<VicParticlePointDisplayPostProcess.RawPoint> points = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\s+");
                if (parts.length < 3) {
                    continue;
                }
                double x = Double.parseDouble(parts[0]);
                double y = Double.parseDouble(parts[1]);
                double z = Double.parseDouble(parts[2]);
                float r = 1f;
                float g = 1f;
                float b = 1f;
                if (parts.length >= 6) {
                    r = clamp01(Integer.parseInt(parts[3]) / 255f);
                    g = clamp01(Integer.parseInt(parts[4]) / 255f);
                    b = clamp01(Integer.parseInt(parts[5]) / 255f);
                }
                points.add(new VicParticlePointDisplayPostProcess.RawPoint(x, y, z, r, g, b, 1f));
                if (points.size() >= MAX_FILE_POINTS) {
                    break;
                }
            }
        }
        return points;
    }

    private static List<VicParticlePointDisplayPostProcess.RawPoint> readCsv(Path file) throws Exception {
        List<VicParticlePointDisplayPostProcess.RawPoint> points = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null) {
                return points;
            }
            boolean hasColor = header.toLowerCase(Locale.ROOT).contains("r");
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length < 3) {
                    continue;
                }
                double x = Double.parseDouble(parts[0].trim());
                double y = Double.parseDouble(parts[1].trim());
                double z = Double.parseDouble(parts[2].trim());
                float r = 1f;
                float g = 1f;
                float b = 1f;
                float a = 1f;
                if (hasColor && parts.length >= 6) {
                    r = clamp01(Integer.parseInt(parts[3].trim()) / 255f);
                    g = clamp01(Integer.parseInt(parts[4].trim()) / 255f);
                    b = clamp01(Integer.parseInt(parts[5].trim()) / 255f);
                    if (parts.length >= 7) {
                        a = clamp01(Integer.parseInt(parts[6].trim()) / 255f);
                    }
                }
                points.add(new VicParticlePointDisplayPostProcess.RawPoint(x, y, z, r, g, b, a));
                if (points.size() >= MAX_FILE_POINTS) {
                    break;
                }
            }
        }
        return points;
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
