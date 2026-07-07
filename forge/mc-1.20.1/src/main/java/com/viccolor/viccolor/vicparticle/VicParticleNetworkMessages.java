package com.viccolor.viccolor.vicparticle;



import java.util.function.Supplier;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPresetItem;
import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.network.FriendlyByteBuf;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.network.NetworkEvent;



public final class VicParticleNetworkMessages {



    public static final int MAX_EXPR = 2048;



    private VicParticleNetworkMessages() {}

    private static void runOnClient(Supplier<NetworkEvent.Context> ctx, Runnable task) {
        ctx.get()
                .enqueueWork(
                        () -> {
                            if (ctx.get().getDirection().getReceptionSide() != LogicalSide.CLIENT) {
                                return;
                            }
                            task.run();
                        });
        ctx.get().setPacketHandled(true);
    }



    public record VicParticleClearPacket() {

        public static void encode(VicParticleClearPacket msg, FriendlyByteBuf buf) {}



        public static VicParticleClearPacket decode(FriendlyByteBuf buf) {

            return new VicParticleClearPacket();

        }



        public static void handle(VicParticleClearPacket msg, Supplier<NetworkEvent.Context> ctx) {
            runOnClient(ctx, VicParticleManager::clearAll);
        }

    }

    public record VicParticlePresetReloadPacket(List<VicColorPreset> presets) {

        public static void encode(VicParticlePresetReloadPacket msg, FriendlyByteBuf buf) {
            buf.writeInt(msg.presets.size());
            for (VicColorPreset preset : msg.presets) {
                buf.writeUtf(preset.getName(), MAX_EXPR);
                buf.writeUtf(preset.getCommand(), MAX_EXPR);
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
            List<VicColorPreset> presets = new ArrayList<>(Math.max(size, 0));
            for (int i = 0; i < size; i++) {
                presets.add(new VicColorPreset(
                        buf.readUtf(MAX_EXPR),
                        buf.readUtf(MAX_EXPR),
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

        public static void handle(VicParticlePresetReloadPacket msg, Supplier<NetworkEvent.Context> ctx) {
            runOnClient(
                    ctx,
                    () -> {
                        ParticlePresetManager.getInstance().replaceAllFromServer(msg.presets());
                    });
        }
    }

    public record VicParticleGivePresetItemPacket(String presetName) {
        public static void encode(VicParticleGivePresetItemPacket msg, FriendlyByteBuf buf) {
            buf.writeUtf(msg.presetName(), MAX_EXPR);
        }

        public static VicParticleGivePresetItemPacket decode(FriendlyByteBuf buf) {
            return new VicParticleGivePresetItemPacket(buf.readUtf(MAX_EXPR));
        }

        public static void handle(VicParticleGivePresetItemPacket msg, Supplier<NetworkEvent.Context> ctx) {
            ctx.get()
                    .enqueueWork(
                            () -> {
                                if (ctx.get().getDirection().getReceptionSide() != LogicalSide.SERVER) {
                                    return;
                                }
                                ServerPlayer player = ctx.get().getSender();
                                if (player == null) {
                                    return;
                                }
                                Optional<VicColorPreset> preset =
                                        ParticlePresetManager.getInstance().findByName(msg.presetName());
                                if (preset.isEmpty()) {
                                    return;
                                }
                                ItemStack stack = VicColorPresetItem.createPresetStack(preset.get());
                                if (!player.getInventory().add(stack.copy())) {
                                    player.drop(stack, false);
                                }
                            });
            ctx.get().setPacketHandled(true);
        }
    }



    public record VicParticleSingleSpawnPacket(
            ResourceLocation particleId,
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
            buf.writeResourceLocation(msg.particleId);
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
                    buf.readResourceLocation(),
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

        public static void handle(VicParticleSingleSpawnPacket msg, Supplier<NetworkEvent.Context> ctx) {
            runOnClient(
                    ctx,
                    () -> {
                        if (!(BuiltInRegistries.PARTICLE_TYPE.get(msg.particleId)
                                instanceof net.minecraft.core.particles.SimpleParticleType spt)) {
                            return;
                        }
                        VicParticleManager.spawnSingle(
                                new VicParticleSingleSpawnMessage(
                                        spt,
                                        msg.originX(),
                                        msg.originY(),
                                        msg.originZ(),
                                        msg.startX(),
                                        msg.startY(),
                                        msg.startZ(),
                                        msg.maxAge(),
                                        msg.speedScale(),
                                        msg.exprCurrentX(),
                                        msg.exprCurrentY(),
                                        msg.exprCurrentZ(),
                                        msg.exprColorR(),
                                        msg.exprColorG(),
                                        msg.exprColorB(),
                                        msg.exprColorA(),
                                        msg.exprParticleScale(),
                                        msg.orbitSpec()));
                    });
        }
    }

    public record VicParticleShapeSpawnPacket(
            ResourceLocation particleId,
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
            buf.writeResourceLocation(msg.particleId);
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
                    buf.readResourceLocation(),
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

        public static void handle(VicParticleShapeSpawnPacket msg, Supplier<NetworkEvent.Context> ctx) {
            runOnClient(
                    ctx,
                    () -> {
                        if (!(BuiltInRegistries.PARTICLE_TYPE.get(msg.particleId)
                                instanceof net.minecraft.core.particles.SimpleParticleType spt)) {
                            return;
                        }
                        VicParticleManager.spawnShape(
                                new VicParticleShapeSpawnMessage(
                                        spt,
                                        msg.originX(),
                                        msg.originY(),
                                        msg.originZ(),
                                        msg.maxAge(),
                                        msg.speedScale(),
                                        msg.sampleStart(),
                                        msg.sampleEnd(),
                                        msg.sampleRate(),
                                        msg.exprShapeX(),
                                        msg.exprShapeY(),
                                        msg.exprShapeZ(),
                                        msg.exprSpatialR(),
                                        msg.exprSpatialG(),
                                        msg.exprSpatialB(),
                                        msg.exprSpatialA(),
                                        msg.exprGlobalR(),
                                        msg.exprGlobalG(),
                                        msg.exprGlobalB(),
                                        msg.exprGlobalA(),
                                        msg.drawDuration(),
                                        msg.exprSpatialScale(),
                                        msg.exprGlobalScale(),
                                        msg.transformSpec(),
                                        msg.exprWholeOffsetX(),
                                        msg.exprWholeOffsetY(),
                                        msg.exprWholeOffsetZ(),
                                        msg.exprSelfRotX(),
                                        msg.exprSelfRotY(),
                                        msg.exprSelfRotZ()));
                    });
        }
    }

    public record VicParticleTextSpawnPacket(
            ResourceLocation particleId,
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
            String exprSelfRotZ) {

        private static final int MAX_TEXT = 512;
        private static final int MAX_FONT = 64;

        public static void encode(VicParticleTextSpawnPacket msg, FriendlyByteBuf buf) {
            buf.writeResourceLocation(msg.particleId);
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
        }

        public static VicParticleTextSpawnPacket decode(FriendlyByteBuf buf) {
            return new VicParticleTextSpawnPacket(
                    buf.readResourceLocation(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readUtf(MAX_TEXT),
                    buf.readUtf(MAX_FONT),
                    buf.readInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
                    buf.readUtf(MAX_EXPR),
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

        public static void handle(VicParticleTextSpawnPacket msg, Supplier<NetworkEvent.Context> ctx) {
            runOnClient(
                    ctx,
                    () -> {
                        if (!(BuiltInRegistries.PARTICLE_TYPE.get(msg.particleId)
                                instanceof net.minecraft.core.particles.SimpleParticleType spt)) {
                            return;
                        }
                        VicParticleManager.spawnText(
                                new VicParticleTextSpawnMessage(
                                        spt,
                                        msg.originX(),
                                        msg.originY(),
                                        msg.originZ(),
                                        msg.textContent(),
                                        msg.fontId(),
                                        msg.maxAge(),
                                        msg.speedScale(),
                                        msg.glyphScale(),
                                        msg.pixelStep(),
                                        msg.charSpacing(),
                                        msg.lineSpacing(),
                                        msg.exprSpatialR(),
                                        msg.exprSpatialG(),
                                        msg.exprSpatialB(),
                                        msg.exprSpatialA(),
                                        msg.exprGlobalR(),
                                        msg.exprGlobalG(),
                                        msg.exprGlobalB(),
                                        msg.exprGlobalA(),
                                        msg.drawDuration(),
                                        msg.exprSpatialScale(),
                                        msg.exprGlobalScale(),
                                        msg.transformSpec(),
                                        msg.exprWholeOffsetX(),
                                        msg.exprWholeOffsetY(),
                                        msg.exprWholeOffsetZ(),
                                        msg.exprSelfRotX(),
                                        msg.exprSelfRotY(),
                                        msg.exprSelfRotZ()));
                    });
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
            String exprSelfRotZ) {}

}


