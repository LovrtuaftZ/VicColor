// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.slf4j.Logger;

/** 从 {@code config/viccolor/images/} 读取位图并转为竖直 XY 平面粒子点列。 */
public final class VicParticleImageLoader {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_FILE_PIXELS = 4_000_000;

    private VicParticleImageLoader() {}

    public static List<VicParticleModelSample> load(
            String fileId,
            double modelScale,
            int pointStep,
            int maxPoints,
            double alphaThreshold,
            int rowSpacing,
            int colSpacing) {
        VicParticleImagePaths.ensureImagesDirectory();
        Path file = VicParticleImagePaths.resolveImageFile(fileId);
        if (file == null) {
            LOGGER.warn(
                    "VicColor image: file not found for '{}' in {}",
                    fileId,
                    VicParticleImagePaths.imagesDirectory());
            return List.of();
        }

        int rowStep = Math.max(1, rowSpacing);
        int colStep = Math.max(1, colSpacing);

        try {
            BufferedImage image = ImageIO.read(file.toFile());
            if (image == null) {
                LOGGER.warn("VicColor image: unsupported or unreadable {}", "local asset");
                return List.of();
            }
            int width = image.getWidth();
            int height = image.getHeight();
            if (width <= 0 || height <= 0) {
                return List.of();
            }
            if ((long) width * (long) height > MAX_FILE_PIXELS) {
                LOGGER.warn(
                        "VicColor image: {} exceeds pixel cap ({} > {})",
                        "local asset",
                        (long) width * height,
                        MAX_FILE_PIXELS);
                return List.of();
            }

            List<VicParticlePointDisplayPostProcess.RawPoint> raw =
                    samplePixels(image, alphaThreshold, rowStep, colStep);
            if (raw.isEmpty()) {
                return List.of();
            }

            List<VicParticleModelSample> out =
                    VicParticlePointDisplayPostProcess.fromImageRawPoints(
                            raw, modelScale, pointStep, maxPoints);
            LOGGER.info(
                    "VicColor image: loaded {} from {} (sampled pixels {}, step {}, scale {},"
                            + " row/col spacing {}x{} MC px, alpha >= {})",
                    out.size(),
                    "local asset",
                    raw.size(),
                    Math.max(1, pointStep),
                    modelScale == 0d ? 1d : modelScale,
                    rowStep,
                    colStep,
                    alphaThreshold);
            return out;
        } catch (Exception ex) {
            LOGGER.warn("VicColor image: failed to read {}", ex.getClass().getSimpleName());
            return List.of();
        }
    }

    private static List<VicParticlePointDisplayPostProcess.RawPoint> samplePixels(
            BufferedImage image, double alphaThreshold, int rowSpacing, int colSpacing) {
        int width = image.getWidth();
        int height = image.getHeight();
        double halfW = width * 0.5d;
        double halfH = height * 0.5d;
        float alphaMin = (float) Math.max(0d, Math.min(1d, alphaThreshold));
        double pixel = VicParticleCommandDefaults.MC_PIXEL;

        List<VicParticlePointDisplayPostProcess.RawPoint> out = new ArrayList<>();
        for (int py = 0; py < height; py += rowSpacing) {
            for (int px = 0; px < width; px += colSpacing) {
                int argb = image.getRGB(px, py);
                float a = ((argb >> 24) & 0xFF) / 255f;
                if (a < alphaMin) {
                    continue;
                }
                float r = ((argb >> 16) & 0xFF) / 255f;
                float g = ((argb >> 8) & 0xFF) / 255f;
                float b = (argb & 0xFF) / 255f;
                double x = (px - halfW) * pixel;
                double y = (halfH - py) * pixel;
                double z = 0d;
                out.add(new VicParticlePointDisplayPostProcess.RawPoint(x, y, z, r, g, b, a));
            }
        }
        return out;
    }
}
