// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.viccolor.viccolor.platform.VicColorPaths;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.TreeSet;

/** A server and a remote client never share a catalog implicitly. IDs are not file paths. */
public final class FxLibrary {
    /** Only metadata is needed for browsing. Open and parse a project when it is chosen. */
    /** Optional stage blocking for the original, unmodified work. Editor changes use measured bounds. */
    public record Front(double up, double distance) {}
    public record Builtin(String name, String series, String range, int layers, Front front) {
        public Builtin(String name, String series, String range, int layers) {
            this(name, series, range, layers, null);
        }
        public String id() { return "studio:" + name; }
        public String titleKey() { return "example." + name; }
        public String seriesKey() { return "series." + series; }
        public String rangeKey() { return "range." + range; }
    }

    public static final List<Builtin> CATALOG = List.of(
            new Builtin("blush", "charm", "tiny", 3),
            new Builtin("lodestar", "charm", "tiny", 3),
            new Builtin("moondew", "charm", "tiny", 3),
            new Builtin("tealight", "charm", "tiny", 3),
            new Builtin("waypoint", "quest", "near", 3),
            new Builtin("mintwell", "quest", "near", 3),
            new Builtin("aegis", "quest", "field", 5),
            new Builtin("redzone", "quest", "field", 7),
            new Builtin("sundercut", "duel", "near", 6),
            new Builtin("hoarfrost", "duel", "field", 10),
            new Builtin("gravity", "duel", "field", 7),
            new Builtin("thunderhead", "duel", "vista", 11),
            new Builtin("twin_koi", "wild", "field", 7),
            new Builtin("medusa", "wild", "field", 5),
            new Builtin("cascade", "wild", "vista", 9),
            new Builtin("petalwind", "wild", "vista", 6),
            new Builtin("silkfan", "gala", "field", 7),
            new Builtin("saturnalia", "gala", "vista", 9),
            new Builtin("hanabi", "gala", "vista", 12),
            new Builtin("vow", "gala", "vista", 7),
            new Builtin("orchid", "signature", "field", 11),
            new Builtin("morpho", "signature", "field", 9),
            new Builtin("tempest", "signature", "field", 10),
            new Builtin("polaris", "signature", "vista", 8),
            new Builtin("solstice", "arcana", "field", 7, new Front(23, 71)),
            new Builtin("lunarium", "arcana", "vista", 7, new Front(14, 49)),
            new Builtin("roseglass", "arcana", "field", 7, new Front(16, 49)),
            new Builtin("verdict", "arcana", "vista", 8, new Front(11, 74)),
            new Builtin("andromeda", "cosmos", "mega", 7, new Front(86, 263)),
            new Builtin("horizon", "cosmos", "mega", 7, new Front(53, 172)),
            new Builtin("dyson", "cosmos", "mega", 8, new Front(59, 184)),
            new Builtin("worldtree", "cosmos", "mega", 8, new Front(58, 166)),
            new Builtin("hypercube", "wonders", "mega", 8, new Front(44, 150)),
            new Builtin("rainbow", "wonders", "mega", 10, new Front(0.4, 83)),
            new Builtin("pagoda", "wonders", "mega", 8, new Front(51.5, 159)),
            new Builtin("mobius", "wonders", "mega", 6, new Front(39, 139)),
            new Builtin("fanfare", "ensemble", "vista", 7, new Front(6, 43)),
            new Builtin("lanterns", "ensemble", "vista", 8, new Front(0.4, 94)),
            new Builtin("neoncity", "ensemble", "mega", 7, new Front(42, 165)),
            new Builtin("encore", "ensemble", "mega", 12, new Front(0.4, 102)),
            new Builtin("blue_burst", "basics", "near", 2),
            new Builtin("star_gate", "basics", "field", 3),
            new Builtin("solar_crown", "basics", "near", 3),
            new Builtin("jade_spring", "basics", "near", 3),
            new Builtin("comet", "basics", "field", 2),
            new Builtin("supernova", "basics", "field", 4));
    public static final List<String> BUILTINS = CATALOG.stream().map(Builtin::id).toList();
    public static final List<String> SERIES = CATALOG.stream().map(Builtin::series).distinct().toList();
    public static final List<String> RANGES = CATALOG.stream().map(Builtin::range).distinct().toList();
    private static final java.util.Map<String, Builtin> BY_ID = CATALOG.stream().collect(
            java.util.stream.Collectors.toUnmodifiableMap(Builtin::id, java.util.function.Function.identity()));

    public static Builtin builtin(String id) { return BY_ID.get(id); }
    static Front front(FxProject project) {
        var preset = builtin(project.id());
        if (preset == null || preset.front == null) return null;
        Entry original = BUNDLED.computeIfAbsent(project.id(), FxLibrary::bundled);
        return original.document().project().equals(project) ? preset.front : null;
    }

    private static final String SUFFIX = ".vfx.json";
    private final Path root;

    public record Entry(FxDocument document, String revision) {}

    public static FxLibrary local() { return new FxLibrary(VicColorPaths.configDir().resolve("projects")); }
    public FxLibrary(Path directory) { root = directory.toAbsolutePath().normalize(); }

    public List<String> names() {
        TreeSet<String> custom = new TreeSet<>();
        if (safeDirectory(root)) {
            try (var namespaces = Files.newDirectoryStream(root)) {
                for (Path dir : namespaces) {
                    if (!safeChild(root, dir) || !safeDirectory(dir)) continue;
                    try (var files = Files.newDirectoryStream(dir, "*" + SUFFIX)) {
                        for (Path path : files) {
                            if (!safeChild(dir, path) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
                            String file = path.getFileName().toString();
                            String id = dir.getFileName() + ":" + file.substring(0, file.length() - SUFFIX.length());
                            try { FxProject.checkId(id); } catch (FxError invalid) { continue; }
                            if (!reserved(id)) custom.add(id);
                            if (custom.size() >= 1024) break;
                        }
                    }
                    if (custom.size() >= 1024) break;
                }
            } catch (IOException | java.nio.file.DirectoryIteratorException ignored) {
                // Built-ins remain available. Opening a specific ID reports the actual failure.
            }
        }
        var names = new java.util.ArrayList<>(BUILTINS);
        names.addAll(custom);
        return List.copyOf(names);
    }

    private static boolean reserved(String id) { return builtin(id) != null || FxTemplate.named(id) != null; }

    private static boolean safeDirectory(Path path) {
        return Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(path);
    }

    private static boolean safeChild(Path parent, Path child) throws IOException {
        return !Files.isSymbolicLink(child) && child.toRealPath().getParent().equals(parent.toRealPath());
    }

    private Path path(String id, boolean create) throws IOException {
        FxProject.checkId(id);
        String[] parts = id.split(":");
        Path dir = root.resolve(parts[0]);
        Path file = dir.resolve(parts[1] + SUFFIX);
        if (create) Files.createDirectories(root);
        if (Files.exists(root, LinkOption.NOFOLLOW_LINKS) && !safeDirectory(root)) throw new FxError("id", "path");
        if (create && !Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(dir);
        if (Files.exists(dir, LinkOption.NOFOLLOW_LINKS) && (!safeDirectory(dir) || !safeChild(root, dir))) {
            throw new FxError("id", "path");
        }
        if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)
                && (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !safeChild(dir, file))) {
            throw new FxError("id", "path");
        }
        return file;
    }

    // Only immutable classpath assets can enter this bounded cache. Author files on disk
    // always go through the normal read and revision checks, including after an external edit.
    private static final java.util.concurrent.ConcurrentMap<String, Entry> BUNDLED =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static Entry bundled(String id) {
        String name = "/data/viccolor/projects/" + id.replace(':', '/') + SUFFIX;
        try (InputStream in = FxLibrary.class.getResourceAsStream(name)) {
            if (in == null) throw new FxError(id, "missing", id);
            return read(id, in);
        } catch (IOException ex) { throw new FxError(id, "read"); }
    }

    public Entry open(String id) {
        FxProject.checkId(id);
        try {
            if (builtin(id) != null) return BUNDLED.computeIfAbsent(id, FxLibrary::bundled);
            Path path = path(id, false);
            if (Files.notExists(path)) throw missing(id);
            try (InputStream in = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) { return read(id, in); }
        } catch (IOException e) { throw new FxError(id, "read"); }
    }

    private FxError missing(String id) {
        String suffix = id.substring(id.indexOf(':') + 1);
        var names = names();
        var closest = names.stream().filter(n -> n.substring(n.indexOf(':') + 1).contains(suffix)).toList();
        var shown = closest.isEmpty() ? names : closest;
        return new FxError(id, "missing", String.join(", ", shown.stream().limit(7).toList())
                + (shown.size() > 7 ? " …" : ""));
    }

    private static Entry read(String id, InputStream in) throws IOException {
        byte[] bytes = in.readNBytes(FxDocument.MAX_BYTES + 1);
        if (bytes.length > FxDocument.MAX_BYTES) throw new FxError(id, "length", "" + FxDocument.MAX_BYTES);
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            FxDocument result = FxDocument.read(text);
            if (!id.equals(result.project().id())) throw new FxError("id", "mismatch", id);
            return new Entry(result, FxDocument.digest(text));
        } catch (CharacterCodingException invalid) { throw new FxError(id, "json"); }
    }

    /** null creates only. Replacing requires the exact raw revision the author confirmed. */
    public synchronized Entry save(FxDocument document, String replaceRevision) {
        String id = document.project().id();
        if (reserved(id)) throw new FxError(id, "reserved");
        String text = document.saveText();
        if (!FxDocument.read(text).project().equals(document.project())) throw new FxError(id, "roundtrip");
        try {
            Path file = path(id, true);
            Path temp = Files.createTempFile(file.getParent(), ".vic-", ".tmp");
            try {
                Files.writeString(temp, text, StandardCharsets.UTF_8);
                if (replaceRevision == null) {
                    if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) throw new FxError(id, "exists");
                    Files.move(temp, file); // No REPLACE_EXISTING, including for a concurrent creator.
                } else {
                    if (!open(id).revision().equals(replaceRevision)) throw new FxError(id, "changed");
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally { Files.deleteIfExists(temp); }
            return new Entry(document, FxDocument.digest(text));
        } catch (java.nio.file.FileAlreadyExistsException e) { throw new FxError(id, "exists"); }
        catch (IOException e) { throw new FxError(id, "write"); }
    }
}
