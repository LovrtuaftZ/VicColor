// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;



import java.util.ArrayList;
import java.util.List;

import com.viccolor.viccolor.preset.VicColorPreset;
import net.minecraft.network.FriendlyByteBuf;

import net.minecraft.resources.Identifier;



public final class VicParticleNetworkMessages {



    public static final int MAX_EXPR = 2048;
    /** Matches the vanilla command block editor. A preset can contain several independent formulas. */
    public static final int MAX_PRESET_COMMAND = 32_500;



    private VicParticleNetworkMessages() {}

    



    public record VicParticleClearPacket() {

        public static void encode(VicParticleClearPacket msg, FriendlyByteBuf buf) {}



        public static VicParticleClearPacket decode(FriendlyByteBuf buf) {

            return new VicParticleClearPacket();

        }

    }

    public record VicParticlePresetReloadPacket(List<VicColorPreset> presets) {

        // Leave room for the custom payload envelope. Each UTF-16 unit costs at most
        // three UTF-8 bytes. Six length prefixes and three flags fit in 24 bytes.
        static final int PAGE_BYTES = 512 * 1024;

        public static List<VicParticlePresetReloadPacket> pages(List<VicColorPreset> presets) {
            List<VicParticlePresetReloadPacket> pages = new ArrayList<>();
            int first = 0;
            int used = Integer.BYTES;
            for (int index = 0; index < presets.size(); index++) {
                VicColorPreset preset = presets.get(index);
                int chars = preset.getName().length() + preset.getCommand().length()
                        + preset.getBlockType().length() + preset.getIcon().length()
                        + preset.getFileStem().length() + preset.getCategoryTag().length();
                int bytes = 24 + 3 * chars;
                if (used + bytes > PAGE_BYTES && first < index) {
                    pages.add(new VicParticlePresetReloadPacket(presets.subList(first, index)));
                    first = index;
                    used = Integer.BYTES;
                }
                used += bytes;
            }
            // An empty first page also clears stale entries on the client.
            pages.add(new VicParticlePresetReloadPacket(presets.subList(first, presets.size())));
            return pages;
        }

        public static void encode(VicParticlePresetReloadPacket msg, FriendlyByteBuf buf) {
            buf.writeInt(msg.presets.size());
            for (VicColorPreset preset : msg.presets) {
                buf.writeUtf(preset.getName(), MAX_EXPR);
                buf.writeUtf(preset.getCommand(), MAX_PRESET_COMMAND);
                buf.writeUtf(preset.getBlockType(), MAX_EXPR);
                buf.writeUtf(preset.getIcon(), MAX_EXPR);
                buf.writeBoolean(preset.isBuiltin());
                buf.writeUtf(preset.getFileStem(), MAX_EXPR);
                buf.writeUtf(preset.getCategoryTag(), MAX_EXPR);
                buf.writeBoolean(preset.isConditional());
                buf.writeBoolean(preset.isAlwaysActive());
            }
        }

        public static VicParticlePresetReloadPacket decode(FriendlyByteBuf buf) {
            int size = buf.readInt();
            // Each entry contains six UTF lengths and three booleans at a minimum.
            if (size < 0 || size > buf.readableBytes() / 9) {
                throw new io.netty.handler.codec.DecoderException("Invalid VicColor preset count " + size);
            }
            List<VicColorPreset> presets = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                presets.add(new VicColorPreset(
                        buf.readUtf(MAX_EXPR),
                        buf.readUtf(MAX_PRESET_COMMAND),
                        buf.readUtf(MAX_EXPR),
                        buf.readUtf(MAX_EXPR),
                        buf.readBoolean(),
                        buf.readUtf(MAX_EXPR),
                        buf.readUtf(MAX_EXPR),
                        buf.readBoolean(),
                        buf.readBoolean()));
            }
            return new VicParticlePresetReloadPacket(presets);
        }
    }

    public record VicParticleGivePresetItemPacket(String presetName) {
        public static void encode(VicParticleGivePresetItemPacket msg, FriendlyByteBuf buf) {
            buf.writeUtf(msg.presetName(), MAX_EXPR);
        }

        public static VicParticleGivePresetItemPacket decode(FriendlyByteBuf buf) {
            return new VicParticleGivePresetItemPacket(buf.readUtf(MAX_EXPR));
        }
    }



    public record VicParticleSingleSpawnPacket(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            double startX,
            double startY,
            double startZ,
            int maxAge,
            double speedScale,
            String exprCurrentX,
            String exprCurrentY,
            String exprCurrentZ,
            String exprColorR,
            String exprColorG,
            String exprColorB,
            String exprColorA,
            String exprParticleScale,
            VicParticleSingleOrbitSpec orbitSpec) {

        public static void encode(VicParticleSingleSpawnPacket msg, FriendlyByteBuf buf) {
            Identifier.STREAM_CODEC.encode(buf, msg.particleId);
            buf.writeDouble(msg.originX);
            buf.writeDouble(msg.originY);
            buf.writeDouble(msg.originZ);
            buf.writeDouble(msg.startX);
            buf.writeDouble(msg.startY);
            buf.writeDouble(msg.startZ);
            buf.writeInt(msg.maxAge);
            buf.writeDouble(msg.speedScale);
            buf.writeUtf(msg.exprCurrentX, MAX_EXPR);
            buf.writeUtf(msg.exprCurrentY, MAX_EXPR);
            buf.writeUtf(msg.exprCurrentZ, MAX_EXPR);
            buf.writeUtf(msg.exprColorR, MAX_EXPR);
            buf.writeUtf(msg.exprColorG, MAX_EXPR);
            buf.writeUtf(msg.exprColorB, MAX_EXPR);
            buf.writeUtf(msg.exprColorA, MAX_EXPR);
            buf.writeUtf(msg.exprParticleScale, MAX_EXPR);
            msg.orbitSpec.write(buf);
        }

        public static VicParticleSingleSpawnPacket decode(FriendlyByteBuf buf) {
            return new VicParticleSingleSpawnPacket(
                    Identifier.STREAM_CODEC.decode(buf),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readInt(),
                    buf.readDouble(),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    VicParticleSingleOrbitSpec.read(buf));
        }
    }

    public record VicParticleShapeSpawnPacket(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            int maxAge,
            double speedScale,
            double sampleStart,
            double sampleEnd,
            int sampleRate,
            String exprShapeX,
            String exprShapeY,
            String exprShapeZ,
            String exprSpatialR,
            String exprSpatialG,
            String exprSpatialB,
            String exprSpatialA,
            String exprGlobalR,
            String exprGlobalG,
            String exprGlobalB,
            String exprGlobalA,
            int drawDuration,
            int fadeDuration,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ) {

        public static void encode(VicParticleShapeSpawnPacket msg, FriendlyByteBuf buf) {
            Identifier.STREAM_CODEC.encode(buf, msg.particleId);
            buf.writeDouble(msg.originX);
            buf.writeDouble(msg.originY);
            buf.writeDouble(msg.originZ);
            buf.writeInt(msg.maxAge);
            buf.writeDouble(msg.speedScale);
            buf.writeDouble(msg.sampleStart);
            buf.writeDouble(msg.sampleEnd);
            buf.writeInt(msg.sampleRate);
            buf.writeUtf(msg.exprShapeX, MAX_EXPR);
            buf.writeUtf(msg.exprShapeY, MAX_EXPR);
            buf.writeUtf(msg.exprShapeZ, MAX_EXPR);
            buf.writeUtf(msg.exprSpatialR, MAX_EXPR);
            buf.writeUtf(msg.exprSpatialG, MAX_EXPR);
            buf.writeUtf(msg.exprSpatialB, MAX_EXPR);
            buf.writeUtf(msg.exprSpatialA, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalR, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalG, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalB, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalA, MAX_EXPR);
            buf.writeInt(msg.drawDuration);
            buf.writeInt(msg.fadeDuration);
            buf.writeUtf(msg.exprSpatialScale, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalScale, MAX_EXPR);
            msg.transformSpec.write(buf);
            buf.writeUtf(msg.exprWholeOffsetX, MAX_EXPR);
            buf.writeUtf(msg.exprWholeOffsetY, MAX_EXPR);
            buf.writeUtf(msg.exprWholeOffsetZ, MAX_EXPR);
            buf.writeUtf(msg.exprSelfRotX, MAX_EXPR);
            buf.writeUtf(msg.exprSelfRotY, MAX_EXPR);
            buf.writeUtf(msg.exprSelfRotZ, MAX_EXPR);
        }

        public static VicParticleShapeSpawnPacket decode(FriendlyByteBuf buf) {
            return new VicParticleShapeSpawnPacket(
                    Identifier.STREAM_CODEC.decode(buf),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readInt(),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    VicParticleTransformSpec.read(buf),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR));
        }
    }

    public record VicParticleTextSpawnPacket(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String textContent,
            String fontId,
            int maxAge,
            double speedScale,
            double glyphScale,
            int pixelStep,
            double charSpacing,
            double lineSpacing,
            String exprSpatialR,
            String exprSpatialG,
            String exprSpatialB,
            String exprSpatialA,
            String exprGlobalR,
            String exprGlobalG,
            String exprGlobalB,
            String exprGlobalA,
            int drawDuration,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ,
            double facingYawRad,
            double facingPitchRad,
            java.util.UUID facingEntityId) {

        public static final int MAX_TEXT = 512;
        public static final int MAX_FONT = 64;

        public static void encode(VicParticleTextSpawnPacket msg, FriendlyByteBuf buf) {
            Identifier.STREAM_CODEC.encode(buf, msg.particleId);
            buf.writeDouble(msg.originX);
            buf.writeDouble(msg.originY);
            buf.writeDouble(msg.originZ);
            buf.writeUtf(msg.textContent, MAX_TEXT);
            buf.writeUtf(msg.fontId, MAX_FONT);
            buf.writeInt(msg.maxAge);
            buf.writeDouble(msg.speedScale);
            buf.writeDouble(msg.glyphScale);
            buf.writeInt(msg.pixelStep);
            buf.writeDouble(msg.charSpacing);
            buf.writeDouble(msg.lineSpacing);
            buf.writeUtf(msg.exprSpatialR, MAX_EXPR);
            buf.writeUtf(msg.exprSpatialG, MAX_EXPR);
            buf.writeUtf(msg.exprSpatialB, MAX_EXPR);
            buf.writeUtf(msg.exprSpatialA, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalR, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalG, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalB, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalA, MAX_EXPR);
            buf.writeInt(msg.drawDuration);
            buf.writeUtf(msg.exprSpatialScale, MAX_EXPR);
            buf.writeUtf(msg.exprGlobalScale, MAX_EXPR);
            msg.transformSpec.write(buf);
            buf.writeUtf(msg.exprWholeOffsetX, MAX_EXPR);
            buf.writeUtf(msg.exprWholeOffsetY, MAX_EXPR);
            buf.writeUtf(msg.exprWholeOffsetZ, MAX_EXPR);
            buf.writeUtf(msg.exprSelfRotX, MAX_EXPR);
            buf.writeUtf(msg.exprSelfRotY, MAX_EXPR);
            buf.writeUtf(msg.exprSelfRotZ, MAX_EXPR);
            buf.writeDouble(msg.facingYawRad);
            buf.writeDouble(msg.facingPitchRad);
            buf.writeBoolean(msg.facingEntityId != null);
            if (msg.facingEntityId != null) {
                buf.writeUUID(msg.facingEntityId);
            }
        }

        public static VicParticleTextSpawnPacket decode(FriendlyByteBuf buf) {
            Identifier particleId = Identifier.STREAM_CODEC.decode(buf);
            double originX = buf.readDouble();
            double originY = buf.readDouble();
            double originZ = buf.readDouble();
            String textContent = buf.readUtf(MAX_TEXT);
            String fontId = buf.readUtf(MAX_FONT);
            int maxAge = buf.readInt();
            double speedScale = buf.readDouble();
            double glyphScale = buf.readDouble();
            int pixelStep = buf.readInt();
            double charSpacing = buf.readDouble();
            double lineSpacing = buf.readDouble();
            String exprSpatialR = buf.readUtf(MAX_EXPR);
            String exprSpatialG = buf.readUtf(MAX_EXPR);
            String exprSpatialB = buf.readUtf(MAX_EXPR);
            String exprSpatialA = buf.readUtf(MAX_EXPR);
            String exprGlobalR = buf.readUtf(MAX_EXPR);
            String exprGlobalG = buf.readUtf(MAX_EXPR);
            String exprGlobalB = buf.readUtf(MAX_EXPR);
            String exprGlobalA = buf.readUtf(MAX_EXPR);
            int drawDuration = buf.readInt();
            String exprSpatialScale = buf.readUtf(MAX_EXPR);
            String exprGlobalScale = buf.readUtf(MAX_EXPR);
            VicParticleTransformSpec transformSpec = VicParticleTransformSpec.read(buf);
            String exprWholeOffsetX = buf.readUtf(MAX_EXPR);
            String exprWholeOffsetY = buf.readUtf(MAX_EXPR);
            String exprWholeOffsetZ = buf.readUtf(MAX_EXPR);
            String exprSelfRotX = buf.readUtf(MAX_EXPR);
            String exprSelfRotY = buf.readUtf(MAX_EXPR);
            String exprSelfRotZ = buf.readUtf(MAX_EXPR);
            double facingYawRad = buf.readDouble();
            double facingPitchRad = buf.readDouble();
            java.util.UUID facingEntityId = buf.readBoolean() ? buf.readUUID() : null;
            return new VicParticleTextSpawnPacket(
                    particleId,
                    originX,
                    originY,
                    originZ,
                    textContent,
                    fontId,
                    maxAge,
                    speedScale,
                    glyphScale,
                    pixelStep,
                    charSpacing,
                    lineSpacing,
                    exprSpatialR,
                    exprSpatialG,
                    exprSpatialB,
                    exprSpatialA,
                    exprGlobalR,
                    exprGlobalG,
                    exprGlobalB,
                    exprGlobalA,
                    drawDuration,
                    exprSpatialScale,
                    exprGlobalScale,
                    transformSpec,
                    exprWholeOffsetX,
                    exprWholeOffsetY,
                    exprWholeOffsetZ,
                    exprSelfRotX,
                    exprSelfRotY,
                    exprSelfRotZ,
                    facingYawRad,
                    facingPitchRad,
                    facingEntityId);
        }
    }

    public record VicParticleSingleSpawnMessage(
            net.minecraft.core.particles.SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            double startX,
            double startY,
            double startZ,
            int maxAge,
            double speedScale,
            String exprCurrentX,
            String exprCurrentY,
            String exprCurrentZ,
            String exprColorR,
            String exprColorG,
            String exprColorB,
            String exprColorA,
            String exprParticleScale,
            VicParticleSingleOrbitSpec orbitSpec) {}

    public record VicParticleShapeSpawnMessage(
            net.minecraft.core.particles.SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            int maxAge,
            double speedScale,
            double sampleStart,
            double sampleEnd,
            int sampleRate,
            String exprShapeX,
            String exprShapeY,
            String exprShapeZ,
            String exprSpatialR,
            String exprSpatialG,
            String exprSpatialB,
            String exprSpatialA,
            String exprGlobalR,
            String exprGlobalG,
            String exprGlobalB,
            String exprGlobalA,
            int drawDuration,
            int fadeDuration,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ) {}

    public record VicParticleTextSpawnMessage(
            net.minecraft.core.particles.SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            String textContent,
            String fontId,
            int maxAge,
            double speedScale,
            double glyphScale,
            int pixelStep,
            double charSpacing,
            double lineSpacing,
            String exprSpatialR,
            String exprSpatialG,
            String exprSpatialB,
            String exprSpatialA,
            String exprGlobalR,
            String exprGlobalG,
            String exprGlobalB,
            String exprGlobalA,
            int drawDuration,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ,
            double facingYawRad,
            double facingPitchRad,
            java.util.UUID facingEntityId) {}

    public static final int MAX_DATA_FILE = 128;

    private record PointDisplayPacketFields(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String dataFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ) {}

    private static void encodePointDisplay(PointDisplayPacketFields msg, FriendlyByteBuf buf) {
        Identifier.STREAM_CODEC.encode(buf, msg.particleId);
        buf.writeDouble(msg.originX);
        buf.writeDouble(msg.originY);
        buf.writeDouble(msg.originZ);
        buf.writeUtf(msg.dataFile, MAX_DATA_FILE);
        buf.writeInt(msg.maxAge);
        buf.writeDouble(msg.speedScale);
        buf.writeDouble(msg.modelScale);
        buf.writeInt(msg.pointStep);
        buf.writeInt(msg.maxPoints);
        buf.writeInt(msg.drawDuration);
        buf.writeDouble(msg.brightness);
        buf.writeUtf(msg.exprSpatialScale, MAX_EXPR);
        buf.writeUtf(msg.exprGlobalScale, MAX_EXPR);
        msg.transformSpec.write(buf);
        buf.writeUtf(msg.exprWholeOffsetX, MAX_EXPR);
        buf.writeUtf(msg.exprWholeOffsetY, MAX_EXPR);
        buf.writeUtf(msg.exprWholeOffsetZ, MAX_EXPR);
        buf.writeUtf(msg.exprSelfRotX, MAX_EXPR);
        buf.writeUtf(msg.exprSelfRotY, MAX_EXPR);
        buf.writeUtf(msg.exprSelfRotZ, MAX_EXPR);
    }

    private static PointDisplayPacketFields decodePointDisplay(FriendlyByteBuf buf) {
        return new PointDisplayPacketFields(
                Identifier.STREAM_CODEC.decode(buf),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readUtf(MAX_DATA_FILE),
                buf.readInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readDouble(),
                buf.readUtf(MAX_EXPR),
                buf.readUtf(MAX_EXPR),
                VicParticleTransformSpec.read(buf),
                buf.readUtf(MAX_EXPR),
                buf.readUtf(MAX_EXPR),
                buf.readUtf(MAX_EXPR),
                buf.readUtf(MAX_EXPR),
                buf.readUtf(MAX_EXPR),
                buf.readUtf(MAX_EXPR));
    }

    private static VicParticlePointDisplaySpawnMessage toPointcloudMessage(
            net.minecraft.core.particles.SimpleParticleType spt, PointDisplayPacketFields msg) {
        return new VicParticlePointcloudSpawnMessage(
                spt,
                msg.originX,
                msg.originY,
                msg.originZ,
                msg.dataFile,
                msg.maxAge,
                msg.speedScale,
                msg.modelScale,
                msg.pointStep,
                msg.maxPoints,
                msg.drawDuration,
                msg.brightness,
                msg.exprSpatialScale,
                msg.exprGlobalScale,
                msg.transformSpec,
                msg.exprWholeOffsetX,
                msg.exprWholeOffsetY,
                msg.exprWholeOffsetZ,
                msg.exprSelfRotX,
                msg.exprSelfRotY,
                msg.exprSelfRotZ);
    }

    private static VicParticlePointDisplaySpawnMessage toModelMessage(
            net.minecraft.core.particles.SimpleParticleType spt, PointDisplayPacketFields msg) {
        return new VicParticleModelSpawnMessage(
                spt,
                msg.originX,
                msg.originY,
                msg.originZ,
                msg.dataFile,
                msg.maxAge,
                msg.speedScale,
                msg.modelScale,
                msg.pointStep,
                msg.maxPoints,
                msg.drawDuration,
                msg.brightness,
                msg.exprSpatialScale,
                msg.exprGlobalScale,
                msg.transformSpec,
                msg.exprWholeOffsetX,
                msg.exprWholeOffsetY,
                msg.exprWholeOffsetZ,
                msg.exprSelfRotX,
                msg.exprSelfRotY,
                msg.exprSelfRotZ);
    }

    private static PointDisplayPacketFields fromPointcloudPacket(VicParticlePointcloudSpawnPacket msg) {
        return new PointDisplayPacketFields(
                msg.particleId(),
                msg.originX(),
                msg.originY(),
                msg.originZ(),
                msg.pointcloudFile(),
                msg.maxAge(),
                msg.speedScale(),
                msg.modelScale(),
                msg.pointStep(),
                msg.maxPoints(),
                msg.drawDuration(),
                msg.brightness(),
                msg.exprSpatialScale(),
                msg.exprGlobalScale(),
                msg.transformSpec(),
                msg.exprWholeOffsetX(),
                msg.exprWholeOffsetY(),
                msg.exprWholeOffsetZ(),
                msg.exprSelfRotX(),
                msg.exprSelfRotY(),
                msg.exprSelfRotZ());
    }

    private static PointDisplayPacketFields fromModelPacket(VicParticleModelSpawnPacket msg) {
        return new PointDisplayPacketFields(
                msg.particleId(),
                msg.originX(),
                msg.originY(),
                msg.originZ(),
                msg.modelFile(),
                msg.maxAge(),
                msg.speedScale(),
                msg.modelScale(),
                msg.pointStep(),
                msg.maxPoints(),
                msg.drawDuration(),
                msg.brightness(),
                msg.exprSpatialScale(),
                msg.exprGlobalScale(),
                msg.transformSpec(),
                msg.exprWholeOffsetX(),
                msg.exprWholeOffsetY(),
                msg.exprWholeOffsetZ(),
                msg.exprSelfRotX(),
                msg.exprSelfRotY(),
                msg.exprSelfRotZ());
    }

    public record VicParticlePointcloudSpawnPacket(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String pointcloudFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ) {

        public static void encode(VicParticlePointcloudSpawnPacket msg, FriendlyByteBuf buf) {
            encodePointDisplay(fromPointcloudPacket(msg), buf);
        }

        public static VicParticlePointcloudSpawnPacket decode(FriendlyByteBuf buf) {
            PointDisplayPacketFields f = decodePointDisplay(buf);
            return new VicParticlePointcloudSpawnPacket(
                    f.particleId,
                    f.originX,
                    f.originY,
                    f.originZ,
                    f.dataFile,
                    f.maxAge,
                    f.speedScale,
                    f.modelScale,
                    f.pointStep,
                    f.maxPoints,
                    f.drawDuration,
                    f.brightness,
                    f.exprSpatialScale,
                    f.exprGlobalScale,
                    f.transformSpec,
                    f.exprWholeOffsetX,
                    f.exprWholeOffsetY,
                    f.exprWholeOffsetZ,
                    f.exprSelfRotX,
                    f.exprSelfRotY,
                    f.exprSelfRotZ);
        }
    }

    public record VicParticleModelSpawnPacket(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String modelFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ) {

        public static void encode(VicParticleModelSpawnPacket msg, FriendlyByteBuf buf) {
            encodePointDisplay(fromModelPacket(msg), buf);
        }

        public static VicParticleModelSpawnPacket decode(FriendlyByteBuf buf) {
            PointDisplayPacketFields f = decodePointDisplay(buf);
            return new VicParticleModelSpawnPacket(
                    f.particleId,
                    f.originX,
                    f.originY,
                    f.originZ,
                    f.dataFile,
                    f.maxAge,
                    f.speedScale,
                    f.modelScale,
                    f.pointStep,
                    f.maxPoints,
                    f.drawDuration,
                    f.brightness,
                    f.exprSpatialScale,
                    f.exprGlobalScale,
                    f.transformSpec,
                    f.exprWholeOffsetX,
                    f.exprWholeOffsetY,
                    f.exprWholeOffsetZ,
                    f.exprSelfRotX,
                    f.exprSelfRotY,
                    f.exprSelfRotZ);
        }
    }

    private record ImageDisplayPacketFields(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String imageFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            double alphaThreshold,
            int rowSpacing,
            int colSpacing,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ) {}

    private static void encodeImageDisplay(ImageDisplayPacketFields msg, FriendlyByteBuf buf) {
        encodePointDisplay(
                new PointDisplayPacketFields(
                        msg.particleId,
                        msg.originX,
                        msg.originY,
                        msg.originZ,
                        msg.imageFile,
                        msg.maxAge,
                        msg.speedScale,
                        msg.modelScale,
                        msg.pointStep,
                        msg.maxPoints,
                        msg.drawDuration,
                        msg.brightness,
                        msg.exprSpatialScale,
                        msg.exprGlobalScale,
                        msg.transformSpec,
                        msg.exprWholeOffsetX,
                        msg.exprWholeOffsetY,
                        msg.exprWholeOffsetZ,
                        msg.exprSelfRotX,
                        msg.exprSelfRotY,
                        msg.exprSelfRotZ),
                buf);
        buf.writeDouble(msg.alphaThreshold);
        buf.writeVarInt(msg.rowSpacing);
        buf.writeVarInt(msg.colSpacing);
    }

    private static ImageDisplayPacketFields decodeImageDisplay(FriendlyByteBuf buf) {
        PointDisplayPacketFields base = decodePointDisplay(buf);
        double alphaThreshold = buf.readDouble();
        int rowSpacing = buf.readVarInt();
        int colSpacing = buf.readVarInt();
        return new ImageDisplayPacketFields(
                base.particleId,
                base.originX,
                base.originY,
                base.originZ,
                base.dataFile,
                base.maxAge,
                base.speedScale,
                base.modelScale,
                base.pointStep,
                base.maxPoints,
                base.drawDuration,
                base.brightness,
                alphaThreshold,
                rowSpacing,
                colSpacing,
                base.exprSpatialScale,
                base.exprGlobalScale,
                base.transformSpec,
                base.exprWholeOffsetX,
                base.exprWholeOffsetY,
                base.exprWholeOffsetZ,
                base.exprSelfRotX,
                base.exprSelfRotY,
                base.exprSelfRotZ);
    }

    private static ImageDisplayPacketFields fromImagePacket(VicParticleImageSpawnPacket msg) {
        return new ImageDisplayPacketFields(
                msg.particleId(),
                msg.originX(),
                msg.originY(),
                msg.originZ(),
                msg.imageFile(),
                msg.maxAge(),
                msg.speedScale(),
                msg.modelScale(),
                msg.pointStep(),
                msg.maxPoints(),
                msg.drawDuration(),
                msg.brightness(),
                msg.alphaThreshold(),
                msg.rowSpacing(),
                msg.colSpacing(),
                msg.exprSpatialScale(),
                msg.exprGlobalScale(),
                msg.transformSpec(),
                msg.exprWholeOffsetX(),
                msg.exprWholeOffsetY(),
                msg.exprWholeOffsetZ(),
                msg.exprSelfRotX(),
                msg.exprSelfRotY(),
                msg.exprSelfRotZ());
    }

    private static VicParticleImageSpawnMessage toImageMessage(
            net.minecraft.core.particles.SimpleParticleType spt, ImageDisplayPacketFields msg) {
        return new VicParticleImageSpawnMessage(
                spt,
                msg.originX,
                msg.originY,
                msg.originZ,
                msg.imageFile,
                msg.maxAge,
                msg.speedScale,
                msg.modelScale,
                msg.pointStep,
                msg.maxPoints,
                msg.drawDuration,
                msg.brightness,
                msg.alphaThreshold,
                msg.rowSpacing,
                msg.colSpacing,
                msg.exprSpatialScale,
                msg.exprGlobalScale,
                msg.transformSpec,
                msg.exprWholeOffsetX,
                msg.exprWholeOffsetY,
                msg.exprWholeOffsetZ,
                msg.exprSelfRotX,
                msg.exprSelfRotY,
                msg.exprSelfRotZ);
    }

    public record VicParticleImageSpawnPacket(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String imageFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            double alphaThreshold,
            int rowSpacing,
            int colSpacing,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ) {

        public static void encode(VicParticleImageSpawnPacket msg, FriendlyByteBuf buf) {
            encodeImageDisplay(fromImagePacket(msg), buf);
        }

        public static VicParticleImageSpawnPacket decode(FriendlyByteBuf buf) {
            ImageDisplayPacketFields f = decodeImageDisplay(buf);
            return new VicParticleImageSpawnPacket(
                    f.particleId,
                    f.originX,
                    f.originY,
                    f.originZ,
                    f.imageFile,
                    f.maxAge,
                    f.speedScale,
                    f.modelScale,
                    f.pointStep,
                    f.maxPoints,
                    f.drawDuration,
                    f.brightness,
                    f.alphaThreshold,
                    f.rowSpacing,
                    f.colSpacing,
                    f.exprSpatialScale,
                    f.exprGlobalScale,
                    f.transformSpec,
                    f.exprWholeOffsetX,
                    f.exprWholeOffsetY,
                    f.exprWholeOffsetZ,
                    f.exprSelfRotX,
                    f.exprSelfRotY,
                    f.exprSelfRotZ);
        }
    }

    public record VicParticlePointcloudSpawnMessage(
            net.minecraft.core.particles.SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            String pointcloudFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ)
            implements VicParticlePointDisplaySpawnMessage {

        @Override
        public String dataFile() {
            return pointcloudFile;
        }
    }

    public record VicParticleModelSpawnMessage(
            net.minecraft.core.particles.SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            String modelFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ)
            implements VicParticlePointDisplaySpawnMessage {

        @Override
        public String dataFile() {
            return modelFile;
        }
    }

    public record VicParticleImageSpawnMessage(
            net.minecraft.core.particles.SimpleParticleType particleType,
            double originX,
            double originY,
            double originZ,
            String imageFile,
            int maxAge,
            double speedScale,
            double modelScale,
            int pointStep,
            int maxPoints,
            int drawDuration,
            double brightness,
            double alphaThreshold,
            int rowSpacing,
            int colSpacing,
            String exprSpatialScale,
            String exprGlobalScale,
            VicParticleTransformSpec transformSpec,
            String exprWholeOffsetX,
            String exprWholeOffsetY,
            String exprWholeOffsetZ,
            String exprSelfRotX,
            String exprSelfRotY,
            String exprSelfRotZ)
            implements VicParticlePointDisplaySpawnMessage {

        @Override
        public String dataFile() {
            return imageFile;
        }

        @Override
        public double alphaThreshold() {
            return alphaThreshold;
        }

        @Override
        public int rowSpacing() {
            return rowSpacing;
        }

        @Override
        public int colSpacing() {
            return colSpacing;
        }
    }

    public record VicParticleEffectsReloadPacket() {
        public static void encode(VicParticleEffectsReloadPacket msg, FriendlyByteBuf buf) {}

        public static VicParticleEffectsReloadPacket decode(FriendlyByteBuf buf) {
            return new VicParticleEffectsReloadPacket();
        }
    }

    public record VicParticleEffectSpawnPacket(
            String effectId,
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            int maxTicks) {

        public static void encode(VicParticleEffectSpawnPacket msg, FriendlyByteBuf buf) {
            buf.writeUtf(msg.effectId(), MAX_EXPR);
            Identifier.STREAM_CODEC.encode(buf, msg.particleId);
            buf.writeDouble(msg.originX);
            buf.writeDouble(msg.originY);
            buf.writeDouble(msg.originZ);
            buf.writeInt(msg.maxTicks);
        }

        public static VicParticleEffectSpawnPacket decode(FriendlyByteBuf buf) {
            return new VicParticleEffectSpawnPacket(
                    buf.readUtf(MAX_EXPR),
                    Identifier.STREAM_CODEC.decode(buf),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readInt());
        }
    }

    /**
     * PNG 序列贴图面片播放（1080p 友好：客户端流式解码，不按像素生成粒子）。
     *
     * @param widthBlocks 面片世界宽度（方块）；高度按帧宽高比推算
     * @param fps 目标帧率；客户端按 20 TPS 累积
     * @param loop 非 0 则循环
     */
    public record VicParticleSequenceSpawnPacket(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String sequenceId,
            int maxAge,
            double widthBlocks,
            double fps,
            int loop) {

        public static void encode(VicParticleSequenceSpawnPacket msg, FriendlyByteBuf buf) {
            Identifier.STREAM_CODEC.encode(buf, msg.particleId);
            buf.writeDouble(msg.originX);
            buf.writeDouble(msg.originY);
            buf.writeDouble(msg.originZ);
            buf.writeUtf(msg.sequenceId(), MAX_EXPR);
            buf.writeVarInt(msg.maxAge);
            buf.writeDouble(msg.widthBlocks);
            buf.writeDouble(msg.fps);
            buf.writeVarInt(msg.loop);
        }

        public static VicParticleSequenceSpawnPacket decode(FriendlyByteBuf buf) {
            return new VicParticleSequenceSpawnPacket(
                    Identifier.STREAM_CODEC.decode(buf),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readUtf(MAX_EXPR),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readVarInt());
        }
    }

    public record VicParticleSequenceSpawnMessage(
            Identifier particleId,
            double originX,
            double originY,
            double originZ,
            String sequenceId,
            int maxAge,
            double widthBlocks,
            double fps,
            int loop) {}
}
