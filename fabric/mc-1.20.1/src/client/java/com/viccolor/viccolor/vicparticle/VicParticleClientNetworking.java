package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.vicparticle.debug.VicParticlePerfHud;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class VicParticleClientNetworking {

    private VicParticleClientNetworking() {}

    public static void sendToServer(int type, FriendlyByteBuf payload) {
        FriendlyByteBuf out = PacketByteBufs.create();
        out.writeVarInt(type);
        out.writeBytes(payload);
        ClientPlayNetworking.send(VicParticleNetworking.CHANNEL, out);
    }

    public static void registerClientReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(
                VicParticleNetworking.CHANNEL,
                (client, handler, buf, responseSender) -> {
                    int type = buf.readVarInt();
                    // 必须在回调返回前复制 payload：Fabric 会在回调结束后释放 buf，
                    // client.execute 异步执行时直接读 buf 会触发 refCnt: 0。
                    byte[] payload = new byte[buf.readableBytes()];
                    buf.readBytes(payload);
                    client.execute(() -> {
                        FriendlyByteBuf copy = PacketByteBufs.create();
                        copy.writeBytes(payload);
                        try {
                            handleClientPacket(type, copy);
                        } finally {
                            copy.release();
                        }
                    });
                });
    }

    private static void handleClientPacket(int type, FriendlyByteBuf buf) {
        switch (type) {
            case VicParticleNetworking.CLEAR -> VicParticleManager.clearAll();
            case VicParticleNetworking.SINGLE_SPAWN -> handleSingleSpawn(buf);
            case VicParticleNetworking.SHAPE_SPAWN -> handleShapeSpawn(buf);
            case VicParticleNetworking.TEXT_SPAWN -> handleTextSpawn(buf);
            case VicParticleNetworking.PRESET_RELOAD -> handlePresetReload(buf);
            case VicParticleNetworking.POINTCLOUD_SPAWN -> handlePointcloudSpawn(buf);
            case VicParticleNetworking.MODEL_SPAWN -> handleModelSpawn(buf);
            case VicParticleNetworking.IMAGE_SPAWN -> handleImageSpawn(buf);
            case VicParticleNetworking.EFFECTS_RELOAD -> handleEffectsReload(buf);
            case VicParticleNetworking.EFFECT_SPAWN -> handleEffectSpawn(buf);
            case VicParticleNetworking.STATS_REQUEST -> handleStatsRequest();
            case VicParticleNetworking.GPU_AUDIT_REQUEST -> handleGpuAuditRequest();
            default -> {}
        }
    }

    private static void handleStatsRequest() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        for (String line : VicParticlePerfHud.currentLines()) {
            mc.player.displayClientMessage(Component.literal(line), false);
        }
    }

    private static void handleGpuAuditRequest() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        for (String line :
                com.viccolor.viccolor.vicparticle.gpu.VicGpuSimReadbackAudit.formatLines()) {
            mc.player.displayClientMessage(Component.literal(line), false);
        }
    }

    private static void handleSingleSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleSingleSpawnPacket msg =
                VicParticleNetworkMessages.VicParticleSingleSpawnPacket.decode(buf);
        SimpleParticleType spt = resolveSimpleParticle(msg.particleId());
        if (spt == null) {
            return;
        }
        VicParticleManager.spawnSingle(
                new VicParticleNetworkMessages.VicParticleSingleSpawnMessage(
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
    }

    private static void handleShapeSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleShapeSpawnPacket msg =
                VicParticleNetworkMessages.VicParticleShapeSpawnPacket.decode(buf);
        SimpleParticleType spt = resolveSimpleParticle(msg.particleId());
        if (spt == null) {
            return;
        }
        VicParticleManager.spawnShape(
                new VicParticleNetworkMessages.VicParticleShapeSpawnMessage(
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
                        msg.fadeDuration(),
                        msg.exprSpatialScale(),
                        msg.exprGlobalScale(),
                        msg.transformSpec(),
                        msg.exprWholeOffsetX(),
                        msg.exprWholeOffsetY(),
                        msg.exprWholeOffsetZ(),
                        msg.exprSelfRotX(),
                        msg.exprSelfRotY(),
                        msg.exprSelfRotZ()));
    }

    private static void handleTextSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleTextSpawnPacket msg =
                VicParticleNetworkMessages.VicParticleTextSpawnPacket.decode(buf);
        SimpleParticleType spt = resolveSimpleParticle(msg.particleId());
        if (spt == null) {
            return;
        }
        VicParticleManager.spawnText(
                new VicParticleNetworkMessages.VicParticleTextSpawnMessage(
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
                        msg.exprSelfRotZ(),
                        msg.facingYawRad(),
                        msg.facingPitchRad(),
                        msg.facingEntityId()));
    }

    private static void handlePresetReload(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticlePresetReloadPacket msg =
                VicParticleNetworkMessages.VicParticlePresetReloadPacket.decode(buf);
        com.viccolor.viccolor.preset.ParticlePresetManager.getInstance().replaceAllFromServer(msg.presets());
    }

    private static void handlePointcloudSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket msg =
                VicParticleNetworkMessages.VicParticlePointcloudSpawnPacket.decode(buf);
        SimpleParticleType spt = resolveSimpleParticle(msg.particleId());
        if (spt == null) {
            return;
        }
        VicParticleManager.spawnPointcloud(
                new VicParticleNetworkMessages.VicParticlePointcloudSpawnMessage(
                        spt,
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
                        msg.exprSelfRotZ()));
    }

    private static void handleModelSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleModelSpawnPacket msg =
                VicParticleNetworkMessages.VicParticleModelSpawnPacket.decode(buf);
        SimpleParticleType spt = resolveSimpleParticle(msg.particleId());
        if (spt == null) {
            return;
        }
        VicParticleManager.spawnModel(
                new VicParticleNetworkMessages.VicParticleModelSpawnMessage(
                        spt,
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
                        msg.exprSelfRotZ()));
    }

    private static void handleImageSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleImageSpawnPacket msg =
                VicParticleNetworkMessages.VicParticleImageSpawnPacket.decode(buf);
        SimpleParticleType spt = resolveSimpleParticle(msg.particleId());
        if (spt == null) {
            return;
        }
        VicParticleManager.spawnImage(
                new VicParticleNetworkMessages.VicParticleImageSpawnMessage(
                        spt,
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
                        msg.exprSelfRotZ()));
    }

    private static void handleEffectsReload(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleEffectsReloadPacket.decode(buf);
        com.viccolor.viccolor.scriptengine.ScriptEffectPaths.ensureEffectsDirectory();
        com.viccolor.viccolor.scriptengine.ScriptManager.getInstance()
                .reloadAllEffectsAsync(
                        () ->
                                com.viccolor.viccolor.scriptengine.ScriptEmitterManager.getInstance()
                                        .flushPendingSpawnsIfReady());
    }

    private static void handleEffectSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleEffectSpawnPacket msg =
                VicParticleNetworkMessages.VicParticleEffectSpawnPacket.decode(buf);
        SimpleParticleType spt = resolveSimpleParticle(msg.particleId());
        if (spt == null) {
            return;
        }
        com.viccolor.viccolor.scriptengine.ScriptEmitterManager.getInstance()
                .spawnEffect(
                        msg.effectId(),
                        spt,
                        msg.originX(),
                        msg.originY(),
                        msg.originZ(),
                        msg.maxTicks());
    }

    private static SimpleParticleType resolveSimpleParticle(ResourceLocation particleId) {
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(particleId) instanceof SimpleParticleType spt)) {
            return null;
        }
        return spt;
    }
}
