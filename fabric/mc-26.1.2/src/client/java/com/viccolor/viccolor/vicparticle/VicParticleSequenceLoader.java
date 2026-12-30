// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.VicColorFabric;
import java.io.BufferedReader;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * 解析 PNG 序列来源：优先 {@code config/viccolor/sequences/&lt;id&gt;/}，否则资源包 {@code
 * &lt;ns&gt;:sequences/&lt;id&gt;/}。
 */
public final class VicParticleSequenceLoader {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 1080p 为目标上限；允许略大一档以兼容常见导出。 */
    public static final int MAX_FRAME_WIDTH = 1920;
    public static final int MAX_FRAME_HEIGHT = 1080;

    private VicParticleSequenceLoader() {}

    public record FrameSource(Path diskPath, Identifier resourceId) {
        public boolean isDisk() {
            return diskPath != null;
        }
    }

    public record SequenceData(
            String sequenceId,
            List<FrameSource> frames,
            double manifestFps,
            int manifestLoop,
            int frameWidth,
            int frameHeight) {
        public int frameCount() {
            return frames.size();
        }
    }

    public static Optional<SequenceData> load(String sequenceId) {
        if (sequenceId == null || sequenceId.isBlank()) {
            return Optional.empty();
        }
        Optional<SequenceData> fromConfig = loadFromConfig(sequenceId);
        if (fromConfig.isPresent()) {
            return fromConfig;
        }
        return loadFromResources(sequenceId);
    }

    private static Optional<SequenceData> loadFromConfig(String sequenceId) {
        VicParticleSequencePaths.ensureSequencesDirectory();
        String localId = stripNamespace(sequenceId);
        Path dir = VicParticleSequencePaths.resolveSequenceDirectory(localId);
        if (dir == null) {
            return Optional.empty();
        }

        double fps = VicParticleCommandDefaults.SEQUENCE_FPS;
        int loop = VicParticleCommandDefaults.SEQUENCE_LOOP;
        List<FrameSource> frames = new ArrayList<>();

        Path manifest = VicParticleSequencePaths.resolveManifest(dir);
        if (manifest != null) {
            try (BufferedReader reader = Files.newBufferedReader(manifest, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (root.has("fps")) {
                    fps = root.get("fps").getAsDouble();
                }
                if (root.has("loop")) {
                    JsonElement loopEl = root.get("loop");
                    if (loopEl.isJsonPrimitive() && loopEl.getAsJsonPrimitive().isBoolean()) {
                        loop = loopEl.getAsBoolean() ? 1 : 0;
                    } else {
                        loop = loopEl.getAsInt();
                    }
                }
                if (root.has("frames") && root.get("frames").isJsonArray()) {
                    JsonArray arr = root.getAsJsonArray("frames");
                    for (JsonElement el : arr) {
                        Path frame = dir.resolve(el.getAsString()).normalize();
                        if (!frame.startsWith(dir.normalize()) || !Files.isRegularFile(frame)) {
                            LOGGER.warn("VicColor sequence: missing local frame");
                            continue;
                        }
                        frames.add(new FrameSource(frame, null));
                    }
                }
            } catch (Exception ex) {
                LOGGER.warn("VicColor sequence: failed to parse {}", manifest, ex);
            }
        }

        if (frames.isEmpty()) {
            for (Path frame : VicParticleSequencePaths.listFrameFiles(dir)) {
                frames.add(new FrameSource(frame, null));
            }
        }

        if (frames.isEmpty()) {
            LOGGER.warn("VicColor sequence: no local frames");
            return Optional.empty();
        }

        int[] size = probeSize(frames.get(0));
        if (size == null) {
            return Optional.empty();
        }
        if (!acceptResolution(size[0], size[1], sequenceId)) {
            return Optional.empty();
        }

        LOGGER.info(
                "VicColor sequence: loaded '{}' from config ({} frames, {}x{}, fps hint {})",
                localId,
                frames.size(),
                size[0],
                size[1],
                fps);
        return Optional.of(new SequenceData(localId, List.copyOf(frames), fps, loop, size[0], size[1]));
    }

    private static Optional<SequenceData> loadFromResources(String sequenceId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return Optional.empty();
        }
        ResourceManager rm = mc.getResourceManager();
        Identifier base = parseResourceBase(sequenceId);
        if (base == null) {
            return Optional.empty();
        }

        double fps = VicParticleCommandDefaults.SEQUENCE_FPS;
        int loop = VicParticleCommandDefaults.SEQUENCE_LOOP;
        List<FrameSource> frames = new ArrayList<>();

        Identifier manifestId =
                Identifier.fromNamespaceAndPath(base.getNamespace(), base.getPath() + "/sequence.json");
        Optional<Resource> manifestRes = rm.getResource(manifestId);
        if (manifestRes.isPresent()) {
            try (BufferedReader reader =
                    new BufferedReader(
                            new java.io.InputStreamReader(
                                    manifestRes.get().open(), StandardCharsets.UTF_8))) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (root.has("fps")) {
                    fps = root.get("fps").getAsDouble();
                }
                if (root.has("loop")) {
                    JsonElement loopEl = root.get("loop");
                    if (loopEl.isJsonPrimitive() && loopEl.getAsJsonPrimitive().isBoolean()) {
                        loop = loopEl.getAsBoolean() ? 1 : 0;
                    } else {
                        loop = loopEl.getAsInt();
                    }
                }
                if (root.has("frames") && root.get("frames").isJsonArray()) {
                    for (JsonElement el : root.getAsJsonArray("frames")) {
                        Identifier frameId =
                                Identifier.fromNamespaceAndPath(
                                        base.getNamespace(), base.getPath() + "/" + el.getAsString());
                        if (rm.getResource(frameId).isEmpty()) {
                            LOGGER.warn("VicColor sequence: missing resource frame {}", frameId);
                            continue;
                        }
                        frames.add(new FrameSource(null, frameId));
                    }
                }
            } catch (Exception ex) {
                LOGGER.warn("VicColor sequence: failed to parse resource {}", manifestId, ex);
            }
        }

        if (frames.isEmpty()) {
            String prefix = base.getPath() + "/";
            Map<Identifier, Resource> found =
                    rm.listResources(
                            "sequences",
                            id ->
                                    id.getNamespace().equals(base.getNamespace())
                                            && id.getPath().startsWith(prefix)
                                            && isImagePath(id.getPath()));
            found.keySet().stream()
                    .sorted(Comparator.comparing(Identifier::getPath))
                    .forEach(id -> frames.add(new FrameSource(null, id)));
        }

        if (frames.isEmpty()) {
            return Optional.empty();
        }

        int[] size = probeSize(frames.get(0));
        if (size == null) {
            return Optional.empty();
        }
        if (!acceptResolution(size[0], size[1], sequenceId)) {
            return Optional.empty();
        }

        LOGGER.info(
                "VicColor sequence: loaded '{}' from resources ({} frames, {}x{})",
                sequenceId,
                frames.size(),
                size[0],
                size[1]);
        return Optional.of(
                new SequenceData(sequenceId, List.copyOf(frames), fps, loop, size[0], size[1]));
    }

    private static boolean acceptResolution(int width, int height, String sequenceId) {
        if (width <= 0 || height <= 0) {
            return false;
        }
        if (width > MAX_FRAME_WIDTH || height > MAX_FRAME_HEIGHT) {
            LOGGER.warn(
                    "VicColor sequence: '{}' frame {}x{} exceeds max {}x{} (1080p target)",
                    sequenceId,
                    width,
                    height,
                    MAX_FRAME_WIDTH,
                    MAX_FRAME_HEIGHT);
            return false;
        }
        return true;
    }

    private static int[] probeSize(FrameSource frame) {
        try (InputStream in = openFrame(frame)) {
            if (in == null) {
                return null;
            }
            com.mojang.blaze3d.platform.NativeImage image =
                    com.mojang.blaze3d.platform.NativeImage.read(in);
            try {
                return new int[] {image.getWidth(), image.getHeight()};
            } finally {
                image.close();
            }
        } catch (Exception ex) {
            LOGGER.warn("VicColor sequence: failed to probe frame {}", describe(frame), ex);
            return null;
        }
    }

    public static InputStream openFrame(FrameSource frame) throws Exception {
        if (frame.isDisk()) {
            return Files.newInputStream(frame.diskPath());
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || frame.resourceId() == null) {
            return null;
        }
        Optional<Resource> res = mc.getResourceManager().getResource(frame.resourceId());
        return res.isPresent() ? res.get().open() : null;
    }

    public static String describe(FrameSource frame) {
        if (frame.isDisk()) {
            return frame.diskPath().toString();
        }
        return String.valueOf(frame.resourceId());
    }

    private static String stripNamespace(String sequenceId) {
        int colon = sequenceId.indexOf(':');
        if (colon < 0) {
            return VicParticleSequencePaths.normalizeSequenceId(sequenceId);
        }
        return VicParticleSequencePaths.normalizeSequenceId(sequenceId.substring(colon + 1));
    }

    private static Identifier parseResourceBase(String sequenceId) {
        String raw = sequenceId.replace('\\', '/').trim();
        if (raw.isEmpty() || raw.contains("..")) {
            return null;
        }
        String namespace = VicColorFabric.MOD_ID;
        String path = raw;
        int colon = raw.indexOf(':');
        if (colon >= 0) {
            namespace = raw.substring(0, colon);
            path = raw.substring(colon + 1);
        }
        if (namespace.isEmpty() || path.isEmpty()) {
            return null;
        }
        if (!path.startsWith("sequences/")) {
            path = "sequences/" + path;
        }
        return Identifier.tryParse(namespace + ":" + path);
    }

    private static boolean isImagePath(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png")
                || lower.endsWith(".jpg")
                || lower.endsWith(".jpeg")
                || lower.endsWith(".gif")
                || lower.endsWith(".bmp")
                || lower.endsWith(".webp");
    }
}
