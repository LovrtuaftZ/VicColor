// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

/** 客户端序列播放器注册表与 tick。 */
public final class VicParticleSequenceManager {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Object LOCK = new Object();
    private static final List<VicParticleSequencePlayer> PLAYERS = new ArrayList<>();
    private static boolean registered;

    private VicParticleSequenceManager() {}

    public static void registerClientEvents() {
        if (registered) {
            return;
        }
        registered = true;
        ClientTickEvents.END_CLIENT_TICK.register(VicParticleSequenceManager::onClientTickEnd);
        VicParticleSequenceRenderer.register();
    }

    public static void spawn(VicParticleNetworkMessages.VicParticleSequenceSpawnMessage msg) {
        var loaded = VicParticleSequenceLoader.load(msg.sequenceId());
        if (loaded.isEmpty()) {
            LOGGER.warn("VicColor sequence: not found '{}'", msg.sequenceId());
            notifyPlayer("commands.viccolor.vicparticle.sequence_missing", msg.sequenceId());
            return;
        }
        VicParticleSequenceLoader.SequenceData data = loaded.get();
        double fps = msg.fps() > 0d ? msg.fps() : data.manifestFps();
        int loop = msg.loop();
        VicParticleSequencePlayer player =
                new VicParticleSequencePlayer(
                        data,
                        msg.originX(),
                        msg.originY(),
                        msg.originZ(),
                        msg.widthBlocks(),
                        fps,
                        loop,
                        msg.maxAge());
        if (player.isDead()) {
            notifyPlayer("commands.viccolor.vicparticle.sequence_failed", msg.sequenceId());
            return;
        }
        synchronized (LOCK) {
            PLAYERS.add(player);
        }
        LOGGER.info(
                "VicColor sequence: playing '{}' ({} frames, {}x{}, fps {}, width {} blocks)",
                data.sequenceId(),
                data.frameCount(),
                data.frameWidth(),
                data.frameHeight(),
                fps,
                msg.widthBlocks());
    }

    public static void clearAll() {
        synchronized (LOCK) {
            for (VicParticleSequencePlayer player : PLAYERS) {
                player.dispose();
            }
            PLAYERS.clear();
        }
    }

    static List<VicParticleSequencePlayer> snapshotAlive() {
        synchronized (LOCK) {
            return List.copyOf(PLAYERS);
        }
    }

    private static void onClientTickEnd(Minecraft mc) {
        if (mc.level != null && mc.isPaused()) {
            return;
        }
        if (mc.level == null) {
            if (!PLAYERS.isEmpty()) {
                clearAll();
            }
            return;
        }
        synchronized (LOCK) {
            Iterator<VicParticleSequencePlayer> it = PLAYERS.iterator();
            while (it.hasNext()) {
                VicParticleSequencePlayer player = it.next();
                if (!player.tick()) {
                    it.remove();
                }
            }
        }
    }

    private static void notifyPlayer(String key, Object arg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.translatable(key, arg));
        }
    }
}
