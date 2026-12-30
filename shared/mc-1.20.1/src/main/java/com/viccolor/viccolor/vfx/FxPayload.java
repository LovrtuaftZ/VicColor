// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Versioned server-to-client state. The wire envelope never includes commands or file names. */
public record FxPayload(Kind kind, ResourceLocation world, int id, long base, int age, boolean paused,
                        Vec3 anchor, String definition, List<Mark> marks) {
    public enum Kind { START, CLOCK, TRAIL, STOP }
    private static final Kind[] KINDS = Kind.values();

    public record Mark(int layer, int tick, double x, double y, double z, double phase) {
        public Mark {
            if (layer < 0 || layer >= FxTemplate.MAX_LAYERS || tick < 0 || tick > FxTemplate.MAX_DURATION
                    || !Double.isFinite(x + y + z + phase) || phase < 0) {
                throw new IllegalArgumentException("Malformed VFX trail");
            }
        }
    }

    /** Versions 1–3 have the same envelope. Version 4 adds rotation only to START. */
    public record V4(FxPayload state, float yaw) {
        public V4(FxPayload state) { this(state, 0); }
        public V4 {
            if (!Float.isFinite(yaw) || Math.abs(yaw) > 180) throw new IllegalArgumentException("Stage rotation");
            if (state.kind != Kind.START) yaw = 0;
        }
    }

    private static final ResourceLocation[] CHANNELS = new ResourceLocation[FxDocument.VERSION];
    static {
        for (int i = 0; i < CHANNELS.length; i++) {
            CHANNELS[i] = Objects.requireNonNull(ResourceLocation.tryBuild("viccolor", "vfx_v" + (i + 1)));
        }
    }

    public static ResourceLocation channel(int format) {
        if (format < 1 || format > CHANNELS.length) throw new IllegalArgumentException("Unknown VFX channel");
        return CHANNELS[format - 1];
    }

    static void encode(int format, FriendlyByteBuf out, FxPayload state, float yaw) {
        state.write(out);
        if (format == 4 && state.kind == Kind.START) out.writeFloat(yaw);
    }

    public static V4 decode(int format, FriendlyByteBuf in) {
        FxPayload state = read(in);
        float yaw = format == 4 && state.kind == Kind.START ? in.readFloat() : 0;
        if (in.isReadable()) throw new IllegalArgumentException("Trailing VFX data");
        return new V4(state, yaw);
    }

    // No reference to Minecraft's client classes in a dedicated server's class loader.
    @FunctionalInterface
    public interface Receiver { void receive(FxPayload packet, float yaw); }
    private static volatile Receiver client;

    public static void bindClient(Receiver receiver) {
        client = Objects.requireNonNull(receiver);
    }

    /** Both loader adapters invoke this on the game thread after checking the connection. */
    public static void deliver(V4 message) {
        Receiver listener = client;
        if (listener != null) listener.receive(message.state, message.yaw);
    }

    private static final int MAX_MARKS = FxTemplate.MAX_LAYERS * 122;

    public FxPayload {
        marks = List.copyOf(marks);
        if (id < 1 || age < 0 || age > FxTemplate.MAX_DURATION || marks.size() > MAX_MARKS
                || (kind == Kind.TRAIL && marks.size() > FxTemplate.MAX_LAYERS)
                || !Double.isFinite(anchor.x + anchor.y + anchor.z)
                || Math.max(Math.max(Math.abs(anchor.x), Math.abs(anchor.y)), Math.abs(anchor.z)) > 32_000_000) {
            throw new IllegalArgumentException("Malformed VFX state");
        }
    }

    private void write(FriendlyByteBuf out) {
        out.writeEnum(kind);
        out.writeResourceLocation(world);
        out.writeVarInt(id);
        if (kind == Kind.STOP) return;
        out.writeVarLong(base);
        out.writeVarInt(age);
        out.writeBoolean(paused);
        if (kind == Kind.START) {
            out.writeDouble(anchor.x);
            out.writeDouble(anchor.y);
            out.writeDouble(anchor.z);
            out.writeUtf(definition, FxDocument.MAX_BYTES);
        }
        out.writeVarInt(marks.size());
        for (Mark mark : marks) {
            out.writeVarInt(mark.layer);
            out.writeVarInt(mark.tick);
            out.writeDouble(mark.x);
            out.writeDouble(mark.y);
            out.writeDouble(mark.z);
            out.writeDouble(mark.phase);
        }
    }

    private static FxPayload read(FriendlyByteBuf in) {
        int ordinal = in.readVarInt();
        if (ordinal < 0 || ordinal >= KINDS.length) throw new IllegalArgumentException("Unknown VFX packet");
        Kind kind = KINDS[ordinal];
        ResourceLocation world = in.readResourceLocation();
        int id = in.readVarInt();
        if (kind == Kind.STOP) return stop(world, id);
        long base = in.readVarLong();
        int age = in.readVarInt();
        boolean paused = in.readBoolean();
        Vec3 anchor = Vec3.ZERO;
        String definition = "";
        if (kind == Kind.START) {
            anchor = new Vec3(in.readDouble(), in.readDouble(), in.readDouble());
            definition = in.readUtf(FxDocument.MAX_BYTES);
        }
        int count = in.readVarInt();
        if (count < 0 || count > (kind == Kind.TRAIL ? FxTemplate.MAX_LAYERS : MAX_MARKS)) {
            throw new IllegalArgumentException("VFX history exceeds limit");
        }
        List<Mark> marks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            marks.add(new Mark(in.readVarInt(), in.readVarInt(), in.readDouble(),
                    in.readDouble(), in.readDouble(), in.readDouble()));
        }
        return new FxPayload(kind, world, id, base, age, paused, anchor, definition, marks);
    }

    public static FxPayload stop(ResourceLocation world, int id) {
        return new FxPayload(Kind.STOP, world, id, 0, 0, false, Vec3.ZERO, "", List.of());
    }
}
