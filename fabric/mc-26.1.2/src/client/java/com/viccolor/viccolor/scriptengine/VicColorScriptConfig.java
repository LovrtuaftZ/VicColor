// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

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
 * Python Script Engine 配置：{@code config/viccolor_script.properties}。
 *
 * <p>阶段三：可配置预热延迟、Graal 引擎磁盘缓存、就绪后预编译特效。
 */
public final class VicColorScriptConfig {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CONFIG_FILE_NAME = "viccolor_script.properties";

    private static final String KEY_WARMUP_DELAY_TICKS = "warmup_delay_ticks";
    private static final String KEY_WARMUP_ON_JOIN = "warmup_on_join";
    private static final String KEY_PRELOAD_EFFECTS_ON_READY = "preload_effects_on_ready";
    private static final String KEY_ENABLE_GRAAL_ENGINE_CACHE = "enable_graal_engine_cache";
    private static final String KEY_MAX_PENDING_SPAWNS = "max_pending_spawns";
    private static final String KEY_SCRIPT_SIM_HZ = "script_sim_hz";
    private static final String KEY_SCRIPT_MAX_STEPS_PER_FRAME = "script_max_steps_per_frame";

    public static final int DEFAULT_WARMUP_DELAY_TICKS = 60;
    public static final int DEFAULT_MAX_PENDING_SPAWNS = 64;

    private static volatile int warmupDelayTicks = DEFAULT_WARMUP_DELAY_TICKS;
    private static volatile boolean warmupOnJoin = true;
    private static volatile boolean preloadEffectsOnReady = true;
    private static volatile boolean enableGraalEngineCache = false;
    private static volatile int maxPendingSpawns = DEFAULT_MAX_PENDING_SPAWNS;

    private VicColorScriptConfig() {}

    public static int warmupDelayTicks() {
        return warmupDelayTicks;
    }

    public static boolean warmupOnJoin() {
        return warmupOnJoin;
    }

    public static boolean preloadEffectsOnReady() {
        return preloadEffectsOnReady;
    }

    public static boolean enableGraalEngineCache() {
        return enableGraalEngineCache;
    }

    public static int maxPendingSpawns() {
        return maxPendingSpawns;
    }

    public static void loadFromDisk() {
        Path path = configPath();
        Properties props = new Properties();
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException ex) {
                LOGGER.warn("VicColor Script config: failed to read {}", path.getFileName());
            }
        } else {
            writeDefaultConfig(path);
        }
        applyProperties(props);
        ScriptSimSettings.applyFromConfig(
                scriptSimHzFromFile(props), scriptMaxStepsPerFrameFromFile(props));
        LOGGER.info(
                "VicColor Script config: warmup_delay_ticks={} warmup_on_join={} preload_on_ready={} graal_cache={} max_pending_spawns={} script_sim_hz={} script_max_steps_per_frame={} (file: {})",
                warmupDelayTicks,
                warmupOnJoin,
                preloadEffectsOnReady,
                enableGraalEngineCache,
                maxPendingSpawns,
                ScriptSimSettings.simHz(),
                ScriptSimSettings.maxStepsPerFrame(),
                path.getFileName());
    }

    public static void reload() {
        loadFromDisk();
    }

    /**
     * 将 {@code script_sim_hz} 写入 {@code config/viccolor_script.properties} 并设为配置默认。
     *
     * @return 是否成功写盘
     */
    public static boolean persistScriptSimHz(int hz) {
        int clamped = ScriptSimSettings.clampSimHz(hz);
        Path path = configPath();
        Properties props = new Properties();
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException ex) {
                LOGGER.warn("VicColor Script config: failed to read {} for simhz save", path.getFileName());
                return false;
            }
        } else {
            writeDefaultConfig(path);
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException ex) {
                LOGGER.warn("VicColor Script config: failed to read {} after create", path.getFileName());
                return false;
            }
        }

        props.setProperty(KEY_SCRIPT_SIM_HZ, Integer.toString(clamped));
        try (var writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            props.store(writer, "VicColor Python Script Engine settings");
        } catch (IOException ex) {
            LOGGER.warn("VicColor Script config: failed to write {}", path.getFileName());
            return false;
        }

        ScriptSimSettings.commitConfiguredSimHz(clamped);
        LOGGER.info("VicColor Script config: persisted script_sim_hz={} (file: {})", clamped, path.getFileName());
        return true;
    }

    private static void applyProperties(Properties props) {
        warmupDelayTicks =
                parseInt(
                        props.getProperty(KEY_WARMUP_DELAY_TICKS),
                        DEFAULT_WARMUP_DELAY_TICKS,
                        0,
                        20 * 60 * 10);
        warmupOnJoin = parseBoolean(props.getProperty(KEY_WARMUP_ON_JOIN), true);
        preloadEffectsOnReady =
                parseBoolean(props.getProperty(KEY_PRELOAD_EFFECTS_ON_READY), true);
        enableGraalEngineCache =
                parseBoolean(props.getProperty(KEY_ENABLE_GRAAL_ENGINE_CACHE), false);
        maxPendingSpawns =
                parseInt(
                        props.getProperty(KEY_MAX_PENDING_SPAWNS),
                        DEFAULT_MAX_PENDING_SPAWNS,
                        1,
                        1024);
    }

    private static int scriptSimHzFromFile(Properties props) {
        return parseInt(
                props.getProperty(KEY_SCRIPT_SIM_HZ),
                ScriptSimSettings.DEFAULT_SIM_HZ,
                ScriptSimSettings.MIN_SIM_HZ,
                ScriptSimSettings.MAX_SIM_HZ);
    }

    private static int scriptMaxStepsPerFrameFromFile(Properties props) {
        return parseInt(
                props.getProperty(KEY_SCRIPT_MAX_STEPS_PER_FRAME),
                ScriptSimSettings.DEFAULT_MAX_STEPS_PER_FRAME,
                1,
                32);
    }

    private static int parseInt(String raw, int defaultValue, int min, int max) {
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(raw.trim())));
        } catch (NumberFormatException ex) {
            LOGGER.warn(
                    "VicColor Script config: invalid integer '{}', using default {}",
                    raw,
                    defaultValue);
            return defaultValue;
        }
    }

    private static boolean parseBoolean(String raw, boolean defaultValue) {
        if (raw == null) {
            return defaultValue;
        }
        String value = raw.trim().toLowerCase();
        return switch (value) {
            case "true", "1", "yes", "on" -> true;
            case "false", "0", "no", "off" -> false;
            default -> {
                LOGGER.warn(
                        "VicColor Script config: invalid boolean '{}', using default {}",
                        raw,
                        defaultValue);
                yield defaultValue;
            }
        };
    }

    private static void writeDefaultConfig(Path path) {
        try {
            Files.createDirectories(path.getParent());
            String content =
                    """
                    # VicColor Python Script Engine settings
                    # Delay after joining a world before background GraalPy warmup (20 ticks = 1 second).
                    %s=%d
                    # Pre-warm the engine automatically when entering a world.
                    %s=true
                    # Load bundled effects after warmup. External scripts require local consent before their code runs.
                    %s=true
                    # GraalVM disk cache (requires Enterprise; CE builds ignore/fallback automatically).
                    %s=false
                    # Max queued /particlevic effect spawns while engine is still warming up.
                    %s=%d
                    # Python effect simulation rate (Hz); independent of MC 20 tick/s. Formula particles unchanged.
                    %s=%d
                    # Max script sim steps per render frame (prevents catch-up stutter).
                    %s=%d
                    """
                            .formatted(
                                    KEY_WARMUP_DELAY_TICKS,
                                    DEFAULT_WARMUP_DELAY_TICKS,
                                    KEY_WARMUP_ON_JOIN,
                                    KEY_PRELOAD_EFFECTS_ON_READY,
                                    KEY_ENABLE_GRAAL_ENGINE_CACHE,
                                    KEY_MAX_PENDING_SPAWNS,
                                    DEFAULT_MAX_PENDING_SPAWNS,
                                    KEY_SCRIPT_SIM_HZ,
                                    ScriptSimSettings.DEFAULT_SIM_HZ,
                                    KEY_SCRIPT_MAX_STEPS_PER_FRAME,
                                    ScriptSimSettings.DEFAULT_MAX_STEPS_PER_FRAME);
            Files.writeString(path, content, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            LOGGER.warn("VicColor Script config: could not write default {}", path.getFileName());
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
