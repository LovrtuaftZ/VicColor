// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.viccolor.viccolor.vicparticle.debug.VicParticlePerfHud;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorParticleMenuScreen;
import com.viccolor.viccolor.vfx.FxClient;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class VicParticleClientNetworking {

    private static boolean hasServerPresets;

    private VicParticleClientNetworking() {}

    public static void sendToServer(int type, FriendlyByteBuf payload) {
        byte[] data = new byte[payload.readableBytes()];
        payload.getBytes(payload.readerIndex(), data);
        payload.release();
        ClientPlayNetworking.send(new VicParticleC2SPayload(type, data));
    }

    public static void restoreLocalPresets() {
        if (!hasServerPresets) return;
        hasServerPresets = false;
        ParticlePresetManager.getInstance().reloadAllPresets();
    }

    public static void registerClientReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(
                VicParticleS2CPayload.ID,
                (payload, context) -> context.client().execute(() -> {
                    FriendlyByteBuf buf = VicParticleS2CPayload.decodePayload(payload);
                    try {
                        handleClientPacket(payload.messageType(), buf);
                    } finally {
                        buf.release();
                    }
                }));
    }

    private static void handleClientPacket(int type, FriendlyByteBuf buf) {
        switch (type) {
            case VicParticleNetworking.CLEAR -> {
                FxClient.clearWorld();
                VicParticleManager.clearAll();
            }
            case VicParticleNetworking.SINGLE_SPAWN -> handleSingleSpawn(buf);
            case VicParticleNetworking.SHAPE_SPAWN -> handleShapeSpawn(buf);
            case VicParticleNetworking.TEXT_SPAWN -> handleTextSpawn(buf);
            case VicParticleNetworking.PRESET_RELOAD -> handlePresetReload(buf, false);
            case VicParticleNetworking.PRESET_APPEND -> handlePresetReload(buf, true);
            case VicParticleNetworking.POINTCLOUD_SPAWN -> handlePointcloudSpawn(buf);
            case VicParticleNetworking.MODEL_SPAWN -> handleModelSpawn(buf);
            case VicParticleNetworking.IMAGE_SPAWN -> handleImageSpawn(buf);
            case VicParticleNetworking.SEQUENCE_SPAWN -> handleSequenceSpawn(buf);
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
            mc.player.sendSystemMessage(Component.literal(line));
        }
    }

    private static void handleGpuAuditRequest() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        for (String line :
                com.viccolor.viccolor.vicparticle.gpu.VicGpuSimReadbackAudit.formatLines()) {
            mc.player.sendSystemMessage(Component.literal(line));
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

    private static void handlePresetReload(FriendlyByteBuf buf, boolean append) {
        Minecraft client = Minecraft.getInstance();
        // The integrated server already updated the shared registry from disk.
        if (client.getSingleplayerServer() != null || (append && !hasServerPresets)) return;
        VicParticleNetworkMessages.VicParticlePresetReloadPacket msg =
                VicParticleNetworkMessages.VicParticlePresetReloadPacket.decode(buf);
        if (append) {
            ParticlePresetManager.getInstance().appendFromServer(msg.presets());
        } else {
            ParticlePresetManager.getInstance().replaceAllFromServer(msg.presets());
            hasServerPresets = true;
        }
        if (client.screen instanceof VicColorParticleMenuScreen menu) menu.refreshPresets();
    }

    public static boolean hasServerPresets() {
        return hasServerPresets;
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

    private static void handleSequenceSpawn(FriendlyByteBuf buf) {
        VicParticleNetworkMessages.VicParticleSequenceSpawnPacket msg =
                VicParticleNetworkMessages.VicParticleSequenceSpawnPacket.decode(buf);
        VicParticleSequenceManager.spawn(
                new VicParticleNetworkMessages.VicParticleSequenceSpawnMessage(
                        msg.particleId(),
                        msg.originX(),
                        msg.originY(),
                        msg.originZ(),
                        msg.sequenceId(),
                        msg.maxAge(),
                        msg.widthBlocks(),
                        msg.fps(),
                        msg.loop()));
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
        if (!com.viccolor.viccolor.scriptengine.ScriptEffectPaths.effectExists(msg.effectId())) {
            VicParticleDiagnostics.missing(msg.effectId(), "config/viccolor/effects/");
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

    private static SimpleParticleType resolveSimpleParticle(Identifier particleId) {
        if (!(BuiltInRegistries.PARTICLE_TYPE.getValue(particleId) instanceof SimpleParticleType spt)) {
            return null;
        }
        return spt;
    }
}
