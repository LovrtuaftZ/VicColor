// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.platform.VicColorPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Single source of truth for particle presets.
 *
 * <p>Design goals:
 * <ul>
 *     <li>No static list cache shared outside this manager.</li>
 *     <li>Thread-safe access for command thread and client sync thread.</li>
 *     <li>Built-in and custom presets managed independently.</li>
 * </ul>
 */
public final class ParticlePresetManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String BUILTIN_ROOT = "data/viccolor/presets/builtin/";
    private static final String BUILTIN_INDEX = BUILTIN_ROOT + "index.json";
    private static final Type INDEX_TYPE = new TypeToken<List<String>>() {}.getType();
    private static final ParticlePresetManager INSTANCE = new ParticlePresetManager();

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final List<VicColorPreset> builtinPresets = new ArrayList<>();
    private final List<VicColorPreset> customPresets = new ArrayList<>();

    private ParticlePresetManager() {
    }

    public static ParticlePresetManager getInstance() {
        return INSTANCE;
    }

    public synchronized void reloadAllPresets() {
        loadBuiltinPresets();
        loadCustomPresets();
    }

    public synchronized void loadBuiltinPresets() {
        builtinPresets.clear();
        try (InputStream indexStream = getClassLoader().getResourceAsStream(BUILTIN_INDEX)) {
            if (indexStream == null) {
                LOGGER.warn("VicColor builtin preset index not found: {}", BUILTIN_INDEX);
                return;
            }
            try (Reader reader = new InputStreamReader(indexStream, StandardCharsets.UTF_8)) {
                List<String> presetFiles = gson.fromJson(reader, INDEX_TYPE);
                if (presetFiles == null) {
                    return;
                }
                for (String presetFile : presetFiles) {
                    readBuiltinPreset(presetFile).ifPresent(builtinPresets::add);
                }
            }
        } catch (IOException | JsonParseException exception) {
            LOGGER.error("Failed to load VicColor builtin presets", exception);
        }
    }

    public synchronized void loadCustomPresets() {
        customPresets.clear();
        Path customDir = getCustomPresetDir();
        try {
            Files.createDirectories(customDir);
        } catch (IOException exception) {
            LOGGER.error("Failed to create VicColor custom preset directory: {}", exception.getClass().getSimpleName());
            return;
        }

        try (var pathStream = Files.walk(customDir)) {
            pathStream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".pvic"))
                    .sorted(Comparator.naturalOrder())
                    .forEach(path -> readCustomPreset(path).ifPresent(customPresets::add));
        } catch (IOException exception) {
            LOGGER.error("Cannot read custom presets ({})", exception.getClass().getSimpleName());
        }
    }

    public synchronized void saveCustomPreset(VicColorPreset preset) throws IOException {
        Objects.requireNonNull(preset, "preset");
        if (!preset.isValid()) {
            throw new IllegalArgumentException("Preset must include name, command, blockType and icon");
        }
        Path customDir = getCustomPresetDir();
        Files.createDirectories(customDir);

        Path filePath = customDir.resolve(sanitizeFileName(preset.getName()) + ".pvic");
        PresetFileData data = new PresetFileData(
                preset.getName(),
                preset.getCommand(),
                preset.getBlockType(),
                preset.getIcon(),
                preset.getCategoryTag(),
                preset.isConditional(),
                preset.isAlwaysActive());
        try (Writer writer = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8)) {
            gson.toJson(data, writer);
        }
        loadCustomPresets();
    }

    public synchronized List<VicColorPreset> getAllPresets() {
        Map<String, VicColorPreset> orderedByName = new LinkedHashMap<>();
        for (VicColorPreset preset : builtinPresets) {
            orderedByName.putIfAbsent(preset.getName(), preset);
        }
        for (VicColorPreset preset : customPresets) {
            orderedByName.put(preset.getName(), preset);
        }
        return Collections.unmodifiableList(new ArrayList<>(orderedByName.values()));
    }

    public synchronized Optional<VicColorPreset> findByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return getAllPresets().stream().filter(preset -> preset.getName().equals(name)).findFirst();
    }

    public synchronized int getBuiltinCount() {
        return builtinPresets.size();
    }

    public synchronized int getCustomCount() {
        return customPresets.size();
    }

    public synchronized void replaceAllFromServer(List<VicColorPreset> presets) {
        builtinPresets.clear();
        customPresets.clear();
        appendFromServer(presets);
    }

    public synchronized void appendFromServer(List<VicColorPreset> presets) {
        for (VicColorPreset preset : presets) {
            if (preset == null || !preset.isValid()) {
                continue;
            }
            if (preset.isBuiltin()) {
                builtinPresets.add(preset);
            } else {
                customPresets.add(preset);
            }
        }
    }

    private Optional<VicColorPreset> readBuiltinPreset(String presetFile) {
        if (presetFile == null || presetFile.isBlank()) {
            return Optional.empty();
        }
        String resourcePath = BUILTIN_ROOT + presetFile;
        try (InputStream stream = getClassLoader().getResourceAsStream(resourcePath)) {
            if (stream == null) {
                LOGGER.warn("VicColor builtin preset file not found: {}", resourcePath);
                return Optional.empty();
            }
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return parsePreset(reader, true, resourcePath, getFileStem(presetFile));
            }
        } catch (IOException | JsonParseException exception) {
            LOGGER.error("Failed to load VicColor builtin preset: {}", resourcePath, exception);
            return Optional.empty();
        }
    }

    private Optional<VicColorPreset> readCustomPreset(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return parsePreset(reader, false, path.toString(), getCustomFileStem(path));
        } catch (IOException | JsonParseException exception) {
            LOGGER.error("Failed to load VicColor custom preset: {}", exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private Optional<VicColorPreset> parsePreset(Reader reader, boolean isBuiltin, String source, String fileStem) {
        PresetFileData data = gson.fromJson(reader, PresetFileData.class);
        if (data == null) {
            LOGGER.warn("VicColor preset file is empty: {}", source);
            return Optional.empty();
        }
        VicColorPreset preset = new VicColorPreset(
                data.name,
                data.command,
                data.blockType,
                data.icon,
                isBuiltin,
                fileStem,
                data.tag,
                data.conditional,
                data.alwaysActive);
        if (!preset.isValid()) {
            LOGGER.warn("VicColor preset has missing, oversized or invalid fields: {}", source);
            return Optional.empty();
        }
        return Optional.of(preset);
    }

    private static ClassLoader getClassLoader() {
        return ParticlePresetManager.class.getClassLoader();
    }

    public static Path getCustomPresetDir() {
        return VicColorPaths.configDir().resolve("custom");
    }

    private static String sanitizeFileName(String input) {
        return input.replaceAll("[\\\\/:*?\"<>|]", "_").trim().toLowerCase();
    }

    private static String getFileStem(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0) {
            return fileName.trim();
        }
        return fileName.substring(0, dot).trim();
    }

    private static String getCustomFileStem(Path presetPath) {
        Path customRoot = getCustomPresetDir().toAbsolutePath().normalize();
        Path absolutePreset = presetPath.toAbsolutePath().normalize();
        if (!absolutePreset.startsWith(customRoot)) {
            return getFileStem(presetPath.getFileName().toString());
        }
        Path relative = customRoot.relativize(absolutePreset);
        String relativeText = relative.toString().replace('\\', '/');
        int dot = relativeText.lastIndexOf('.');
        if (dot <= 0) {
            return relativeText;
        }
        return relativeText.substring(0, dot);
    }

    private static final class PresetFileData {
        String name;
        String command;
        String blockType;
        String icon;
        String tag;
        boolean conditional;
        boolean alwaysActive;

        PresetFileData(String name, String command, String blockType, String icon, String tag, boolean conditional, boolean alwaysActive) {
            this.name = name;
            this.command = command;
            this.blockType = blockType;
            this.icon = icon;
            this.tag = tag;
            this.conditional = conditional;
            this.alwaysActive = alwaysActive;
        }
    }
}
