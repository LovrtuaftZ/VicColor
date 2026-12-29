package com.viccolor.viccolor.scriptengine;

import com.viccolor.viccolor.VicColorFabric;
import com.viccolor.viccolor.platform.VicColorPaths;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/** Python 特效脚本：优先 {@code config/viccolor/effects/}，否则回退到 jar 内置 {@code data/viccolor/effects/}。 */
public final class ScriptEffectPaths {

    private static final String BUILTIN_EFFECTS_ROOT = "data/viccolor/effects/";

    /** 随 mod 更新的压测脚本：启动时强制覆盖 config 副本，避免旧版 lifetime/_spawned 残留。 */
    private static final Set<String> FORCE_SYNC_BUILTIN_FILES = Set.of("bench12k.py");

    private ScriptEffectPaths() {}

    /** 已解析的特效脚本来源（配置文件或 jar 内置）。 */
    public record EffectSource(Path path, String source, FileTime lastModified, boolean fromClasspath) {}

    public static Path effectsDirectory() {
        return VicColorPaths.configDir().resolve("effects");
    }

    public static void ensureEffectsDirectory() {
        Path dir = effectsDirectory();
        try {
            Files.createDirectories(dir);
            extractBuiltinDefaults(dir);
        } catch (IOException ignored) {
            // 目录创建失败时由加载器报错
        }
    }

    public static List<String> scanEffectIds() {
        ensureEffectsDirectory();
        Set<String> ids = new LinkedHashSet<>();
        try (var stream = Files.list(effectsDirectory())) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".py"))
                    .map(path -> normalizeId(path.getFileName().toString()))
                    .forEach(ids::add);
        } catch (IOException ignored) {
            // 扫描失败时继续尝试 jar 内置列表
        }
        ids.addAll(listClasspathEffectIds());
        List<String> sorted = new ArrayList<>(ids);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        return sorted;
    }

    public static boolean effectExists(String effectId) {
        if (effectId == null || effectId.isBlank()) {
            return false;
        }
        String id = normalizeId(effectId);
        if (id.isBlank() || id.indexOf(':') >= 0) return false;
        try {
            // 解析和补全阶段只检查文件，实际读取留给脚本线程。
            return Files.isRegularFile(effectsDirectory().resolve(id + ".py"))
                    || ScriptEffectPaths.class.getClassLoader().getResource(BUILTIN_EFFECTS_ROOT + id + ".py") != null;
        } catch (java.nio.file.InvalidPathException invalidName) {
            return false;
        }
    }

    public static Path resolveEffectFile(String effectId) {
        if (effectId == null || effectId.isBlank()) {
            return null;
        }
        String stem = normalizeId(effectId);
        return effectsDirectory().resolve(stem + ".py");
    }

    public static Optional<EffectSource> resolveEffectSource(String effectId) {
        if (effectId == null || effectId.isBlank()) {
            return Optional.empty();
        }
        String stem = normalizeId(effectId);
        Path configFile = effectsDirectory().resolve(stem + ".py");
        if (Files.isRegularFile(configFile)) {
            try {
                return Optional.of(
                        new EffectSource(
                                configFile,
                                Files.readString(configFile),
                                Files.getLastModifiedTime(configFile),
                                false));
            } catch (IOException ignored) {
                return Optional.empty();
            }
        }
        String resourcePath = BUILTIN_EFFECTS_ROOT + stem + ".py";
        try (InputStream in =
                ScriptEffectPaths.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in == null) {
                return Optional.empty();
            }
            return Optional.of(
                    new EffectSource(
                            configFile,
                            new String(in.readAllBytes(), StandardCharsets.UTF_8),
                            classpathLastModified(resourcePath),
                            true));
        } catch (IOException ignored) {
            return Optional.empty();
        }
    }

    public static String normalizeId(String fileName) {
        String name = fileName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".py")) {
            return name.substring(0, name.length() - 3);
        }
        return name;
    }

    private static List<String> listClasspathEffectIds() {
        List<String> ids = new ArrayList<>();
        FabricLoader.getInstance()
                .getModContainer(VicColorFabric.MOD_ID)
                .flatMap(container -> container.findPath("data/viccolor/effects"))
                .ifPresent(
                        root -> {
                            try (var walk = Files.walk(root)) {
                                walk.filter(Files::isRegularFile)
                                        .filter(
                                                path ->
                                                        path.getFileName()
                                                                .toString()
                                                                .toLowerCase(Locale.ROOT)
                                                                .endsWith(".py"))
                                        .map(path -> normalizeId(path.getFileName().toString()))
                                        .forEach(ids::add);
                            } catch (IOException ignored) {
                                // jar 扫描失败时返回空列表
                            }
                        });
        return ids;
    }

    private static FileTime classpathLastModified(String resourcePath) {
        URL url = ScriptEffectPaths.class.getClassLoader().getResource(resourcePath);
        if (url == null) {
            return FileTime.fromMillis(0L);
        }
        try {
            if ("jar".equals(url.getProtocol())) {
                JarURLConnection connection = (JarURLConnection) url.openConnection();
                return FileTime.fromMillis(connection.getJarEntry().getTime());
            }
        } catch (IOException ignored) {
            // 无法读取 jar entry 时间时使用固定值
        }
        return FileTime.fromMillis(0L);
    }

    private static void extractBuiltinDefaults(Path targetDir) throws IOException {
        for (String id : listClasspathEffectIds()) {
            String fileName = id + ".py";
            Path target = targetDir.resolve(fileName);
            boolean forceSync = FORCE_SYNC_BUILTIN_FILES.contains(fileName);
            if (Files.exists(target) && !forceSync) {
                continue;
            }
            String resourcePath = BUILTIN_EFFECTS_ROOT + fileName;
            try (InputStream in =
                    ScriptEffectPaths.class.getClassLoader().getResourceAsStream(resourcePath)) {
                if (in == null) {
                    continue;
                }
                Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
