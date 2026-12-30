// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Versioned S2C-only channel. No command text, local file names, or preview state travel upstream. */
public record FxPayload(Kind kind, Identifier world, int id, long base, int age, boolean paused,
                        Vec3 anchor, String definition, List<Mark> marks) implements CustomPacketPayload {
    public enum Kind { START, CLOCK, TRAIL, STOP }
    public record Mark(int layer, int tick, double x, double y, double z, double phase) {}

    public static final Type<FxPayload> ID = new Type<>(Identifier.fromNamespaceAndPath("viccolor", "vfx_v1"));
    public static final StreamCodec<FriendlyByteBuf, FxPayload> CODEC =
            StreamCodec.ofMember(FxPayload::write, FxPayload::read);
    /** Separate capability: older viewers continue receiving v1 and never parse a v2 definition. */
    public record V2(FxPayload state) implements CustomPacketPayload {
        public static final Type<V2> ID = new Type<>(Identifier.fromNamespaceAndPath("viccolor", "vfx_v2"));
        public static final StreamCodec<FriendlyByteBuf, V2> CODEC = FxPayload.CODEC.map(V2::new, V2::state);
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    /** The envelope is unchanged, but v2 clients do not understand the new shapes. */
    public record V3(FxPayload state) implements CustomPacketPayload {
        public static final Type<V3> ID = new Type<>(Identifier.fromNamespaceAndPath("viccolor", "vfx_v3"));
        public static final StreamCodec<FriendlyByteBuf, V3> CODEC = FxPayload.CODEC.map(V3::new, V3::state);
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    /** Analytic fields, engraved glyphs and spatial arrays require the v4 decoder. */
    public record V4(FxPayload state, float yaw) implements CustomPacketPayload {
        public V4(FxPayload state) { this(state, 0); }
        public V4 {
            if (!Float.isFinite(yaw) || Math.abs(yaw) > 180) throw new IllegalArgumentException("Stage rotation");
            if (state.kind != Kind.START) yaw = 0;
        }
        public static final Type<V4> ID = new Type<>(Identifier.fromNamespaceAndPath("viccolor", "vfx_v4"));
        public static final StreamCodec<FriendlyByteBuf, V4> CODEC = StreamCodec.ofMember(V4::write, V4::read);
        private void write(FriendlyByteBuf out) {
            state.write(out);
            if (state.kind == Kind.START) out.writeFloat(yaw);
        }
        private static V4 read(FriendlyByteBuf in) {
            FxPayload data = FxPayload.read(in);
            return new V4(data, data.kind == Kind.START ? in.readFloat() : 0);
        }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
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

    @Override public Type<? extends CustomPacketPayload> type() { return ID; }

    private void write(FriendlyByteBuf out) {
        out.writeEnum(kind);
        out.writeIdentifier(world);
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
        Kind kind = in.readEnum(Kind.class);
        Identifier world = in.readIdentifier();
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

    public static FxPayload stop(Identifier world, int id) {
        return new FxPayload(Kind.STOP, world, id, 0, 0, false, Vec3.ZERO, "", List.of());
    }
}
