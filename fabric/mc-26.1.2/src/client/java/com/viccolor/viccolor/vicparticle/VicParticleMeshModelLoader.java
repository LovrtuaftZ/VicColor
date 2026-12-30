// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;

/** 从 {@code config/viccolor/models/} 加载 OBJ 并在客户端采样为粒子点。 */
public final class VicParticleMeshModelLoader {

    private static final Logger LOGGER = LogUtils.getLogger();

    private VicParticleMeshModelLoader() {}

    public static List<VicParticleModelSample> load(
            String modelId, double modelScale, int pointStep, int maxPoints) {
        VicParticleModelPaths.ensureModelsDirectory();
        Path file = VicParticleModelPaths.resolveModelFile(modelId);
        if (file == null) {
            LOGGER.warn(
                    "VicColor model: file not found for '{}' in {}",
                    modelId,
                    VicParticleModelPaths.modelsDirectory());
            return List.of();
        }

        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".fbx")) {
            LOGGER.warn(
                    "VicColor model: FBX is not supported in-game; export to OBJ and place in {}",
                    VicParticleModelPaths.modelsDirectory());
            return List.of();
        }
        if (!name.endsWith(".obj")) {
            LOGGER.warn("VicColor model: unsupported extension {}", "local asset");
            return List.of();
        }

        try {
            VicParticleObjParser.ParsedObj parsed = VicParticleObjParser.parse(file);
            List<VicParticlePointDisplayPostProcess.RawPoint> raw =
                    VicParticleMeshSampler.sample(parsed, pointStep, maxPoints);
            if (raw.isEmpty()) {
                LOGGER.warn("VicColor model: no samples from {}", "local asset");
                return List.of();
            }
            List<VicParticleModelSample> out =
                    VicParticlePointDisplayPostProcess.fromRawPoints(raw, modelScale, 1, maxPoints);
            LOGGER.info(
                    "VicColor model: sampled {} from {} ({} tris, scale {})",
                    out.size(),
                    "local asset",
                    parsed.triangles().size(),
                    modelScale == 0d ? 1d : modelScale);
            return out;
        } catch (Exception ex) {
            LOGGER.warn("VicColor model: failed to load {}", ex.getClass().getSimpleName());
            return List.of();
        }
    }
}
