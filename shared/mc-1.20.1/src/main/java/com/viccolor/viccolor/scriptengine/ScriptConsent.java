// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.function.Supplier;

/**
 * Per-world consent for local scripts. The UI never blocks a script worker.
 * A saved decision applies to one file's exact UTF-8 source in one game directory.
 * Keep the decisions outside the modpack so copying a pack cannot bring its own grants.
 */
final class ScriptConsent {
    enum Access { ASK, ALLOW, DENY }
    record Request(String id, String digest) {}
    private record Choice(String text, Access access) {}

    private final Supplier<Path> location;
    private final Map<String, Choice> session = new HashMap<>();
    private final Map<String, Request> pending = new LinkedHashMap<>();
    private final Properties saved = new Properties();
    private boolean loaded;
    private boolean closed;

    ScriptConsent(Supplier<Path> location) {
        this.location = location;
    }

    static Path localFile() {
        String home = System.getProperty("user.home");
        if (home == null || home.isBlank()) throw new IllegalStateException("No local profile");
        String directory = ScriptEffectPaths.effectsDirectory().toAbsolutePath().normalize().toString();
        return Path.of(home, ".viccolor", "script-consent-v1", digest(directory) + ".properties");
    }

    private static String digest(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    synchronized Access check(String id, String text) {
        if (closed) return Access.DENY;
        Choice previous = session.get(id);
        if (previous != null && previous.text().equals(text)) return previous.access();
        load();
        String hash = digest(text);
        String choice = saved.getProperty(digest(id));
        Access access = ("allow:" + hash).equals(choice) ? Access.ALLOW
                : ("deny:" + hash).equals(choice) ? Access.DENY : Access.ASK;
        session.put(id, new Choice(text, access));
        if (access == Access.ASK) pending.put(id, new Request(id, hash));
        else pending.remove(id);
        return access;
    }

    synchronized Request next() {
        return pending.isEmpty() ? null : pending.values().iterator().next();
    }

    synchronized boolean waiting(String id) {
        return pending.containsKey(id);
    }

    synchronized java.util.List<String> retain(java.util.Set<String> ids) {
        var gone = pending.keySet().stream().filter(id -> !ids.contains(id)).toList();
        pending.keySet().retainAll(ids);
        session.keySet().retainAll(ids);
        return gone;
    }

    synchronized void discard(String id) {
        pending.remove(id);
        session.remove(id);
    }

    /** Only a button on the currently shown prompt can grant access. */
    synchronized boolean answer(Request request, boolean allow, boolean remember) {
        if (closed || request == null || pending.get(request.id()) != request) return false;
        String id = request.id();
        pending.remove(id);
        session.put(id, new Choice(session.get(id).text(), allow ? Access.ALLOW : Access.DENY));
        if (!remember) return true;
        saved.setProperty(digest(id), (allow ? "allow:" : "deny:") + request.digest());
        return store();
    }

    synchronized void close() {
        closed = true;
        session.clear();
        pending.clear();
        saved.clear();
    }

    synchronized boolean forgetAll() {
        session.clear();
        pending.clear();
        saved.clear();
        loaded = true;
        try {
            Files.deleteIfExists(location.get());
            return true;
        } catch (IOException | RuntimeException unavailable) {
            return false;
        }
    }

    private void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path file = location.get();
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > 1024 * 1024) return;
            try (var in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                saved.load(in);
            }
        } catch (IOException | RuntimeException invalid) {
            saved.clear();
        }
    }

    private boolean store() {
        try {
            Path file = location.get();
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "choices-", ".tmp");
            try {
                try (var stream = Files.newOutputStream(temp)) {
                    saved.store(stream, "VicColor local script choices");
                }
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            return true;
        } catch (IOException | RuntimeException unavailable) {
            return false;
        }
    }
}
