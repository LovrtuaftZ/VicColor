// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.viccolor.viccolor.platform.VicColorPaths;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A session has a private recovery file. It is never a playable project or a network resource. */
final class FxRecovery {
    private static final int LIMIT = FxDocument.MAX_BYTES * 6;
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread worker = new Thread(r, "viccolor-draft");
        worker.setDaemon(true);
        return worker;
    });
    record Item(String file, long timestamp) {}
    private record Stored(int version, String document, int layer, int tick, String channel, String revision,
                          Map<String,String> input, String baseline) {}
    record Snapshot(FxDocument doc, int layer, int tick, FxChannel channel, String revision,
                    Map<String, String> input, FxDocument baseline) {
        static Snapshot capture(FxDraft draft, FxChannel channel) {
            return new Snapshot(draft.document(), draft.index(), (int) draft.clock().at(FxScene.localTime()),
                    channel, draft.saved() == null ? null : draft.saved().revision(), draft.invalidInputs(), draft.baseline());
        }
    }
    private final Path root;
    private String session = unique();
    private long lastEdit = -1, written = -1;
    private double next, first;
    private boolean owns;
    private volatile boolean failed;
    private volatile CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);

    FxRecovery() { this(VicColorPaths.configDir().resolve("studio/drafts")); }
    FxRecovery(Path root) { this.root = root.toAbsolutePath().normalize(); }
    private static String unique() { return "edit-" + UUID.randomUUID() + ".draft"; }
    static void flushAll() {
        try { IO.submit(() -> {}).get(3, java.util.concurrent.TimeUnit.SECONDS); }
        catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        catch (Exception ignored) { }
    }
    boolean failed() { return failed; }
    boolean backedUp(FxDraft d) { return owns && !failed && pending.isDone() && written == d.generation(); }

    void tick(FxDraft draft, FxChannel channel, double now) {
        if (draft.generation() != lastEdit) {
            if (lastEdit == written) first = now;
            lastEdit = draft.generation();
            next = Math.min(now + 14, first + 80);
        }
        if (lastEdit != written && now >= next && pending.isDone()) store(draft, channel);
    }

    void store(FxDraft draft, FxChannel channel) {
        if (!draft.dirty()) { clear(); written = lastEdit = draft.generation(); return; }
        if (written == draft.generation() && !failed) return;
        written = lastEdit = draft.generation();
        Snapshot snapshot = Snapshot.capture(draft, channel);
        String name = session;
        owns = true;
        pending = CompletableFuture.runAsync(() -> {
            try { write(name, snapshot); failed = false; }
            catch (IOException | RuntimeException e) { failed = true; }
        }, IO);
    }

    void detach() {
        session = unique();
        owns = false;
        lastEdit = written = -1;
    }

    void clear() {
        if (!owns) return;
        String name = session;
        owns = false;
        written = lastEdit = -1;
        pending = CompletableFuture.runAsync(() -> {
            try { if (safe()) Files.deleteIfExists(file(name)); failed = false; }
            catch (IOException | RuntimeException e) { failed = true; }
        }, IO);
    }

    private boolean safe() {
        return Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)
                && Files.isDirectory(root.getParent(), LinkOption.NOFOLLOW_LINKS);
    }
    private Path file(String name) {
        if (name == null || !name.matches("edit-[a-f0-9-]{36}\\.draft")) throw new FxError("draft", "path");
        return root.resolve(name);
    }

    void write(String name, Snapshot s) throws IOException {
        String json = JSON.toJson(new Stored(1, s.doc.saveText(), s.layer, s.tick, s.channel.id(), s.revision, s.input,
                s.doc.sameContent(s.baseline) ? null : s.baseline.saveText()));
        if (json.getBytes(StandardCharsets.UTF_8).length > LIMIT) throw new FxError("draft", "length", ""+LIMIT);
        Path file = file(name);
        Files.createDirectories(root.getParent());
        if (!Files.isDirectory(root.getParent(), LinkOption.NOFOLLOW_LINKS)) throw new FxError("draft", "path");
        Files.createDirectories(root);
        if (!safe()) throw new FxError("draft", "path");
        Path tmp = Files.createTempFile(root, ".recovery-", ".tmp");
        try {
            Files.writeString(tmp, json);
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }

    List<Item> list() {
        if (!safe()) return List.of();
        List<Item> files = new ArrayList<>();
        try (var stream = Files.newDirectoryStream(root, "edit-*.draft")) {
            for (Path p : stream) {
                if (files.size() >= 1024) break;
                String name = p.getFileName().toString();
                if (name.equals(session) || !name.matches("edit-[a-f0-9-]{36}\\.draft")
                        || !Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) continue;
                files.add(new Item(name, Files.getLastModifiedTime(p, LinkOption.NOFOLLOW_LINKS).toMillis()));
            }
        } catch (IOException | java.nio.file.DirectoryIteratorException invalid) { throw new FxError("draft", "read"); }
        files.sort(Comparator.comparingLong(Item::timestamp).reversed());
        return files;
    }

    Snapshot read(String name) {
        if (!safe()) throw new FxError("draft", "path");
        Path path = file(name);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new FxError("draft", "read");
        try (var in = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = in.readNBytes(LIMIT + 1);
            if (bytes.length > LIMIT) throw new FxError("draft", "length", ""+LIMIT);
            Stored v = JSON.fromJson(StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString(), Stored.class);
            if (v == null || v.version != 1 || v.document == null || v.input == null || v.channel == null
                    || v.revision != null && !v.revision.matches("[0-9a-f]{64}")) throw new FxError("draft", "json");
            FxDocument doc = FxDocument.read(v.document);
            FxDocument baseline = v.baseline == null ? doc : FxDocument.read(v.baseline);
            if (!doc.project().id().equals(baseline.project().id())) throw new FxError("draft", "json");
            if (v.layer < 0 || v.layer >= doc.project().layers().size()) throw new FxError("draft", "json");
            var template = doc.project().layers().get(v.layer).spec().template();
            for (var e : v.input.entrySet()) {
                boolean reach = template == FxTemplate.BURST && FxBurstReach.KEY.equals(e.getKey());
                if ((!reach && !template.fields().containsKey(e.getKey())) || e.getValue() == null || e.getValue().length() > 256
                        || e.getValue().chars().anyMatch(Character::isISOControl)) throw new FxError("draft", "json");
            }
            return new Snapshot(doc, v.layer, v.tick, FxChannel.of(v.channel), v.revision, Map.copyOf(v.input), baseline);
        } catch (IOException | JsonParseException | IllegalStateException e) { throw new FxError("draft", "read"); }
    }
}
