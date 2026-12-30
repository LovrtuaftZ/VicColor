// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.viccolor.viccolor.platform.VicColorPaths;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/** Name lookup is also used by the server and tab completion. It must never authorize code. */
public final class ScriptEffectPaths {
    private static final String ROOT = "data/viccolor/effects/";
    private static final Map<String, String> BUILTINS = readBuiltins();

    private ScriptEffectPaths() {}

    public record EffectSource(Path path, String source, FileTime lastModified, boolean fromClasspath) {}

    public static Path effectsDirectory() {
        return VicColorPaths.configDir().resolve("effects");
    }

    private static Map<String, String> readBuiltins() {
        Map<String, String> builtins = new LinkedHashMap<>();
        // An additional file from another mod or resource pack is not a bundled example.
        for (String id : List.of("beam", "bench12k", "circle", "heart", "spiral")) {
            try (InputStream in = ScriptEffectPaths.class.getClassLoader().getResourceAsStream(ROOT + id + ".py")) {
                if (in != null) builtins.put(id, new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException unavailable) {
                // Missing resources never make the corresponding local file trusted.
            }
        }
        return Map.copyOf(builtins);
    }

    public static void ensureEffectsDirectory() {
        Path dir = effectsDirectory();
        try {
            Files.createDirectories(dir);
            if (Files.isSymbolicLink(dir)) return;
            for (var entry : BUILTINS.entrySet()) {
                Path file = dir.resolve(entry.getKey() + ".py");
                if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) continue;
                try {
                    Files.writeString(file, entry.getValue(), java.nio.file.StandardOpenOption.CREATE_NEW);
                } catch (FileAlreadyExistsException race) {
                    // Integrated server and client can both reach this method. Never replace an edit.
                }
            }
        } catch (IOException | SecurityException readOnly) {
            // The bundled versions remain usable in a read-only instance.
        }
    }

    public static List<String> scanEffectIds() {
        ensureEffectsDirectory();
        var ids = new TreeSet<String>();
        ids.addAll(BUILTINS.keySet());
        try (var stream = Files.list(effectsDirectory())) {
            stream.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.toLowerCase(Locale.ROOT).endsWith(".py"))
                    .map(ScriptEffectPaths::normalizeId)
                    .filter(ScriptEffectPaths::validId)
                    .forEach(ids::add);
        } catch (IOException | SecurityException ignored) {
            // Use bundled scripts only.
        }
        return List.copyOf(ids);
    }

    private static boolean validId(String id) {
        return id != null && !id.isBlank() && id.indexOf(':') < 0
                && id.indexOf('/') < 0 && id.indexOf('\\') < 0
                && id.codePoints().noneMatch(c -> Character.isISOControl(c)
                        || Character.getType(c) == Character.FORMAT);
    }

    public static boolean effectExists(String effectId) {
        String id = normalizeId(effectId);
        if (BUILTINS.containsKey(id)) return true;
        Path path = resolveEffectFile(id);
        return path != null && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS);
    }

    public static Path resolveEffectFile(String effectId) {
        String id = normalizeId(effectId);
        if (!validId(id)) return null;
        try {
            return effectsDirectory().resolve(id + ".py");
        } catch (InvalidPathException invalid) {
            return null;
        }
    }

    static Optional<EffectSource> builtin(String id) {
        String source = BUILTINS.get(id);
        return source == null ? Optional.empty()
                : Optional.of(new EffectSource(resolveEffectFile(id), source, FileTime.fromMillis(0L), true));
    }

    /** Compare the exact source that will be compiled, including for a local file shadowing a built-in. */
    public static Optional<EffectSource> resolveEffectSource(String effectId) {
        String id = normalizeId(effectId);
        Path file = resolveEffectFile(id);
        if (file == null) return Optional.empty();
        if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            try {
                String text = Files.readString(file);
                if (!text.equals(BUILTINS.get(id))) {
                    return Optional.of(new EffectSource(file, text, Files.getLastModifiedTime(file), false));
                }
            } catch (IOException | SecurityException ignored) {
                // Never interpret an unreadable local file as trusted.
            }
        }
        return builtin(id);
    }

    public static String normalizeId(String fileName) {
        if (fileName == null) return "";
        String name = fileName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        return name.toLowerCase(Locale.ROOT).endsWith(".py") ? name.substring(0, name.length() - 3) : name;
    }
}
