// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Main server thread. Authoritative clocks and trail observations only; no per-particle simulation. */
public final class FxServer {
    public static final int MAX_INSTANCES = 64;
    public static final int MAX_TOTAL = 131072;
    public static final int MAX_FIELDS = 2 * FxTemplate.MAX_FIELD;
    private static final int PER_OWNER = 24;
    private static final int PAUSE_TIMEOUT = 20 * 60 * 10;
    private static final Map<MinecraftServer, FxServer> SERVERS = new IdentityHashMap<>();
    private final Map<Integer, Instance> live = new LinkedHashMap<>();
    private int nextId = 1;

    public record Status(int id, String name, String tag, int age, int duration, boolean paused) {}
    public record Started(int id, int viewers, int skipped) {}

    private FxServer() {}

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(FxPayload.ID, FxPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(FxPayload.V2.ID, FxPayload.V2.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(FxPayload.V3.ID, FxPayload.V3.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(FxPayload.V4.ID, FxPayload.V4.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            FxServer state = SERVERS.get(server);
            if (state != null) state.tick(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(SERVERS::remove);
    }

    public static FxServer get(MinecraftServer server) {
        return SERVERS.computeIfAbsent(server, ignored -> new FxServer());
    }

    public Started start(CommandSourceStack source, FxRequest request, Vec3 anchor, boolean positioned) {
        return start(source, List.of(new FxShow.Placement(request, anchor, 0)), positioned);
    }

    // Resolve every anchor, cost and entity before assigning IDs. A rejected concert cannot
    // leave a partially booked stage, nor can one of its children consume another's headroom.
    Started start(CommandSourceStack source, List<FxShow.Placement> cues, boolean positioned) {
        if (cues.isEmpty()) throw new IllegalArgumentException("Empty show");
        String owner = FxOrigin.of(source);
        ServerLevel level = source.getLevel();
        int byOwner = 0, points = 0, fields = 0;
        for (Instance entry : live.values()) {
            points += entry.project.peak();
            fields += entry.project.fieldPoints();
            if (entry.owner.equals(owner)) byOwner++;
        }
        if (live.size() + cues.size() > MAX_INSTANCES || byOwner + cues.size() > PER_OWNER) {
            throw new FxError("play", "instances", "" + PER_OWNER, "" + MAX_INSTANCES);
        }
        boolean viewer = source.getPlayer() != null && owner.equals("entity/" + source.getPlayer().getUUID());
        List<List<Track>> bindings = new ArrayList<>(cues.size());
        for (var cue : cues) {
            FxProject project = cue.request().project();
            if (viewer && !canView(source.getPlayer(), project.formatVersion())) throw new FxError("play", "channel");
            points += project.peak();
            fields += project.fieldPoints();
            checkBudget(points, fields);
            Vec3 a = cue.position();
            if (!Double.isFinite(a.x + a.y + a.z) || !Float.isFinite(cue.yaw()) || Math.abs(cue.yaw()) > 180
                    || Math.max(Math.max(Math.abs(a.x), Math.abs(a.y)), Math.abs(a.z)) > 30_000_000)
                throw new FxError("at", "position");
            bindings.add(bind(source, project, positioned, a, level));
        }
        int first = nextId;
        int viewers = level.players().size();
        for (int i = 0; i < cues.size(); i++) {
            var cue = cues.get(i);
            int id;
            do {
                id = nextId++;
                if (nextId > 999999999) nextId = 1;
            } while (live.containsKey(id));
            if (i == 0) first = id;
            Instance instance = new Instance(id, owner, level, cue.request(), cue.position(), bindings.get(i), cue.yaw());
            instance.observe(0);
            live.put(id, instance);
            instance.sync(null);
            viewers = Math.min(viewers, instance.viewers.size());
        }
        return new Started(first, viewers, Math.max(0, level.players().size() - viewers));
    }

    static void checkBudget(int points, int fields) {
        if (fields > MAX_FIELDS) throw new FxError("play", "field_budget", "" + MAX_FIELDS);
        if (points > MAX_TOTAL) throw new FxError("play", "budget", "" + MAX_TOTAL);
    }

    private static List<Track> bind(CommandSourceStack source, FxProject project, boolean positioned,
                                    Vec3 anchor, ServerLevel level) {
        List<Track> tracks = new ArrayList<>();
        for (int i = 0; i < project.layers().size(); i++) {
            FxLayer layer = project.layers().get(i);
            if (layer.spec().template() != FxTemplate.TRAIL) continue;
            Entity target = target(source, layer.spec().get("target"));
            Vec3 offset = positioned ? anchor.subtract(target.position()) : new Vec3(0, 1, 0);
            tracks.add(new Track(i, layer, target.getUUID(), offset, new TrailPath(layer)));
        }
        return tracks;
    }

    private static Entity target(CommandSourceStack source, String value) {
        try {
            StringReader reader = new StringReader(value);
            var selector = EntityArgument.entity().parse(reader, source);
            if (reader.canRead()) throw new FxError("target", "target");
            Entity e = selector.findSingleEntity(source);
            if (e.level() != source.getLevel() || !e.isAlive()) throw new FxError("target", "target");
            return e;
        } catch (CommandSyntaxException e) {
            throw new FxError("target", "target");
        }
    }

    public List<Status> list(CommandSourceStack source) {
        String owner = FxOrigin.of(source);
        List<Status> status = new ArrayList<>();
        for (Instance entry : live.values()) {
            if (!entry.visibleTo(source, owner)) continue;
            status.add(new Status(entry.id, entry.project.id(), entry.tag, entry.age(), entry.clock.duration(), entry.clock.paused()));
        }
        return status;
    }

    public int control(CommandSourceStack source, FxRequest.Control control) {
        String owner = FxOrigin.of(source);
        List<Instance> selected = new ArrayList<>();
        for (Instance entry : live.values()) {
            if (!entry.visibleTo(source, owner) || !control.matches(entry.id, entry.tag)) continue;
            if (control.action() == FxRequest.Action.SEEK && control.tick() > entry.clock.duration()) {
                throw new FxError("time", "limit", FxParam.time(entry.clock.duration()));
            }
            selected.add(entry);
        }
        if (selected.isEmpty()) throw new FxError(control.id() == 0 ? "tag" : "id", "not_found");
        // A failed group seek cannot leave the first N instances at a different time.
        for (Instance entry : selected) {
            long now = entry.level.getGameTime();
            if (control.action() == FxRequest.Action.STOP) {
                entry.stop();
                live.remove(entry.id);
                continue;
            }
            if (control.action() == FxRequest.Action.SEEK) {
                entry.clock.seek(now, control.tick());
                // A live entity has no future trajectory. Seeking begins a fresh strip at its actual position.
                for (Track track : entry.tracks) track.path.clear();
                entry.observed = -1;
                entry.observe(control.tick());
            } else {
                entry.clock.pause(now, control.action() == FxRequest.Action.PAUSE);
            }
            entry.lastControl = source.getServer().getTickCount();
            entry.sync(entry.snapshot(FxPayload.Kind.CLOCK));
        }
        return selected.size();
    }

    public void clear() {
        live.values().forEach(Instance::stop);
        live.clear();
    }

    private void tick(MinecraftServer server) {
        var iterator = live.values().iterator();
        while (iterator.hasNext()) {
            Instance entry = iterator.next();
            int age = entry.age();
            if (server.getLevel(entry.level.dimension()) != entry.level
                    || age >= entry.clock.duration()
                    || (entry.clock.paused() && server.getTickCount() - entry.lastControl >= PAUSE_TIMEOUT)) {
                entry.stop();
                iterator.remove();
            } else {
                entry.sync(entry.clock.paused() ? null : entry.observe(age));
            }
        }
    }

    private record Track(int index, FxLayer layer, UUID target, Vec3 offset, TrailPath path) {
        FxPayload.Mark mark(int i) {
            return new FxPayload.Mark(index, path.tick(i), path.x(i), path.y(i), path.z(i), path.phase(i));
        }
    }

    private static boolean canView(ServerPlayer viewer, int format) {
        return switch (format) {
            case 4 -> ServerPlayNetworking.canSend(viewer, FxPayload.V4.ID);
            case 3 -> ServerPlayNetworking.canSend(viewer, FxPayload.V3.ID);
            case 2 -> ServerPlayNetworking.canSend(viewer, FxPayload.V2.ID);
            case 1 -> ServerPlayNetworking.canSend(viewer, FxPayload.ID);
            default -> false;
        };
    }

    private static final class Instance {
        final int format;
        final int id;
        final String owner, tag, definition;
        final ServerLevel level;
        final FxProject project;
        final FxClock clock;
        final Vec3 anchor;
        final float yaw;
        final List<Track> tracks;
        final Set<ServerPlayer> viewers = Collections.newSetFromMap(new IdentityHashMap<>());
        int observed = -1;
        int lastControl;

        Instance(int id, String owner, ServerLevel level, FxRequest request, Vec3 anchor, List<Track> tracks, float yaw) {
            this.id = id;
            this.owner = owner;
            this.level = level;
            this.anchor = anchor;
            this.yaw = yaw;
            this.tracks = tracks;
            this.project = request.project();
            this.format = project.formatVersion();
            this.tag = request.tag();
            this.definition = request.definition();
            this.clock = new FxClock(project.duration(), level.getGameTime(), 0, false);
            this.lastControl = level.getServer().getTickCount();
        }

        boolean visibleTo(CommandSourceStack source, String author) {
            return source.getLevel() == level && owner.equals(author);
        }

        int age() { return (int) clock.at(level.getGameTime()); }

        FxPayload observe(int age) {
            if (tracks.isEmpty() || observed == age) return null;
            observed = age;
            List<FxPayload.Mark> additions = new ArrayList<>(tracks.size());
            for (Track track : tracks) {
                int tick = age - track.layer.start();
                if (tick < 0 || tick > track.layer.spec().life()) continue;
                Entity target = level.getEntity(track.target);
                if (target == null || !target.isAlive() || target.level() != level) continue;
                Vec3 pos = target.position().add(track.offset).subtract(anchor);
                track.path.record(tick, pos.x, pos.y, pos.z);
                additions.add(track.mark(track.path.count() - 1));
            }
            return additions.isEmpty() ? null : packet(FxPayload.Kind.TRAIL, additions);
        }

        FxPayload snapshot(FxPayload.Kind kind) {
            List<FxPayload.Mark> all = new ArrayList<>();
            for (Track track : tracks) {
                for (int i = 0; i < track.path.count(); i++) all.add(track.mark(i));
            }
            return packet(kind, all);
        }

        FxPayload packet(FxPayload.Kind kind, List<FxPayload.Mark> marks) {
            boolean start = kind == FxPayload.Kind.START;
            return new FxPayload(kind, level.dimension().identifier(), id, level.getGameTime(), age(), clock.paused(),
                    start ? anchor : Vec3.ZERO, start ? definition : "", marks);
        }

        void send(ServerPlayer viewer, FxPayload packet) {
            if (format == 4) ServerPlayNetworking.send(viewer, new FxPayload.V4(packet, yaw));
            else if (format == 3) ServerPlayNetworking.send(viewer, new FxPayload.V3(packet));
            else if (format == 2) ServerPlayNetworking.send(viewer, new FxPayload.V2(packet));
            else ServerPlayNetworking.send(viewer, packet);
        }

        void sync(FxPayload update) {
            // A replacement player object on respawn/reconnect always gets a full current snapshot.
            viewers.removeIf(p -> p.hasDisconnected() || p.isRemoved() || p.level() != level
                    || !canView(p, format));
            FxPayload snapshot = null;
            for (ServerPlayer p : level.players()) {
                if (p.hasDisconnected() || p.isRemoved()) continue;
                if (viewers.contains(p)) {
                    if (update != null) send(p, update);
                } else if (canView(p, format)) {
                    if (snapshot == null) snapshot = snapshot(FxPayload.Kind.START);
                    send(p, snapshot);
                    viewers.add(p);
                }
            }
        }

        void stop() {
            FxPayload packet = FxPayload.stop(level.dimension().identifier(), id);
            for (ServerPlayer p : viewers) {
                if (!p.hasDisconnected() && !p.isRemoved() && p.level() == level
                        && canView(p, format)) send(p, packet);
            }
            viewers.clear();
        }
    }
}
