// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.cpu;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

/**
 * CPU 粒子并行 tick 配置：优先读取 {@code config/viccolor_cpu.properties}，缺失项使用代码内默认值。
 */
public final class VicParticleCpuConfig {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CONFIG_FILE_NAME = "viccolor_cpu.properties";
    private static final String KEY_MIN_PARALLEL = "min_parallel_threshold";
    private static final String KEY_SHAPE_CACHE_MIB = "static_shape_cache_mib";
    private static final int DEFAULT_SHAPE_CACHE_MIB = 32;
    private static volatile int shapeCacheMiB = DEFAULT_SHAPE_CACHE_MIB;

    /** 代码内默认：低于此粒子/work 总量时走单线程，避免小批量并行开销。 */
    public static final int DEFAULT_MIN_PARALLEL_THRESHOLD = 256;

    private static volatile int minParallelThreshold = DEFAULT_MIN_PARALLEL_THRESHOLD;

    private VicParticleCpuConfig() {}

    public static int minParallelThreshold() {
        return minParallelThreshold;
    }

    /** Total live local XYZ payload. Zero disables this optional cache. */
    public static long shapeCacheBytes() {
        return (long) shapeCacheMiB << 20;
    }

    /** 运行时覆盖（供调试或后续 UI 设置）。 */
    public static void setMinParallelThreshold(int value) {
        minParallelThreshold = Math.max(0, value);
    }

    public static void loadFromDisk() {
        Path path = configPath();
        Properties props = new Properties();
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException ex) {
                LOGGER.warn("VicColor CPU config: failed to read {}", path.getFileName());
            }
        } else {
            writeDefaultConfig(path);
        }
        applyProperties(props);
        LOGGER.info(
                "VicColor CPU config: min_parallel_threshold={} static_shape_cache_mib={} (file: {})",
                minParallelThreshold,
                shapeCacheMiB,
                path.getFileName());
    }

    public static void reload() {
        loadFromDisk();
    }

    private static void applyProperties(Properties props) {
        shapeCacheMiB = DEFAULT_SHAPE_CACHE_MIB;
        String budget = props.getProperty(KEY_SHAPE_CACHE_MIB);
        if (budget != null) {
            try {
                shapeCacheMiB = Math.clamp(Integer.parseInt(budget.trim()), 0, 256);
            } catch (NumberFormatException ex) {
                LOGGER.warn("VicColor CPU config: invalid {}={}, using {}", KEY_SHAPE_CACHE_MIB, budget, shapeCacheMiB);
            }
        }
        String raw = props.getProperty(KEY_MIN_PARALLEL);
        if (raw != null) {
            try {
                setMinParallelThreshold(Integer.parseInt(raw.trim()));
            } catch (NumberFormatException ex) {
                LOGGER.warn(
                        "VicColor CPU config: invalid {}={}, using default {}",
                        KEY_MIN_PARALLEL,
                        raw,
                        DEFAULT_MIN_PARALLEL_THRESHOLD);
                setMinParallelThreshold(DEFAULT_MIN_PARALLEL_THRESHOLD);
            }
        } else {
            setMinParallelThreshold(DEFAULT_MIN_PARALLEL_THRESHOLD);
        }
    }

    private static void writeDefaultConfig(Path path) {
        try {
            Files.createDirectories(path.getParent());
            String content =
                    "# VicColor CPU particle tick settings\n"
                            + "# Total particle work (singles + all group particles) below this uses single-thread tick.\n"
                            + KEY_MIN_PARALLEL
                            + "="
                            + DEFAULT_MIN_PARALLEL_THRESHOLD
                            + "\n# Total MiB of static shape coordinates. 0 disables caching.\n"
                            + KEY_SHAPE_CACHE_MIB + "=" + DEFAULT_SHAPE_CACHE_MIB
                            + "\n";
            Files.writeString(path, content, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            LOGGER.warn("VicColor CPU config: could not write default {}", path.getFileName());
        }
    }

    private static Path configPath() {
        Minecraft mc = Minecraft.getInstance();
        Path gameDir =
                mc != null && mc.gameDirectory != null
                        ? mc.gameDirectory.toPath()
                        : Path.of(".");
        return gameDir.resolve("config").resolve(CONFIG_FILE_NAME);
    }
}
