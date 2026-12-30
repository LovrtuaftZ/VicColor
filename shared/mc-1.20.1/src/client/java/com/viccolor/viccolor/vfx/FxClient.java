// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.scriptengine.ScriptEngineClientSetup;
import com.viccolor.viccolor.vicparticle.VicParticleManager;
import com.viccolor.viccolor.vicparticle.VicParticleTextWarmup;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;

public final class FxClient {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<Integer, FxScene> PLAYING = new LinkedHashMap<>();
    private static FxScene preview;
    private static FxScene[] scenes = new FxScene[0];

    private FxClient() {}

    private static boolean attached;
    private static boolean stopping;

    public static void register() {
        FxPayload.bindClient((packet, yaw) -> receive(Minecraft.getInstance(), packet, yaw));
        ScriptEngineClientSetup.register();
        FxLoader.register();
    }

    /** The network disconnect callback can run on Netty without a current GL context. */
    public static void levelChanged(boolean present) {
        com.mojang.blaze3d.systems.RenderSystem.assertOnRenderThread();
        if (stopping) return;
        if (attached) {
            if (present) resetLevel();
            else disconnect();
            VicParticleManager.clearAll();
            if (!present) ScriptEngineClientSetup.disconnect();
        }
        attached = present;
        if (present) {
            FxRenderer.ready();
            ScriptEngineClientSetup.join();
            Minecraft.getInstance().execute(VicParticleTextWarmup::warmupIfNeeded);
        }
    }

    public static void stop() {
        if (stopping) return;
        if (Minecraft.getInstance().screen instanceof FxStudioScreen editor) editor.backup();
        FxRecovery.flushAll();
        if (attached) levelChanged(false);
        else {
            FxFrameLog.finish();
            FxRenderer.clearCache();
        }
        VicParticleManager.onClientStopping();
        stopping = true;
    }

    public static void openStudio(net.minecraft.client.gui.screens.Screen parent) {
        Minecraft.getInstance().setScreen(new FxStudioScreen(parent));
    }

    private static void receive(Minecraft client, FxPayload packet, float yaw) {
        if (stopping || client.level == null || !client.level.dimension().location().equals(packet.world())) return;
        try {
            if (packet.kind() == FxPayload.Kind.STOP) {
                if (PLAYING.remove(packet.id()) != null) rebuild();
                return;
            }
            if (packet.kind() == FxPayload.Kind.START) {
                // Definition bytes, including every curve and option, must match. Project IDs can be reused.
                FxProject project = null;
                for (FxScene running : PLAYING.values()) {
                    if (packet.definition().equals(running.definition)) { project = running.project; break; }
                }
                if (project == null) project = FxDocument.read(packet.definition()).project();
                int count = project.peak(), fields = project.fieldPoints();
                for (var entry : PLAYING.entrySet()) if (entry.getKey() != packet.id()) {
                    count += entry.getValue().project.peak();
                    fields += entry.getValue().project.fieldPoints();
                }
                if (fields > FxServer.MAX_FIELDS) throw new FxError("play", "field_budget", "" + FxServer.MAX_FIELDS);
                if (count > FxServer.MAX_TOTAL || (!PLAYING.containsKey(packet.id()) && PLAYING.size() >= FxServer.MAX_INSTANCES)) {
                    throw new FxError("play", "budget", "" + FxServer.MAX_TOTAL);
                }
                FxClock clock = new FxClock(project.duration(), packet.base(), packet.age(), packet.paused());
                FxScene scene = new FxScene(project, clock, packet.anchor(), false, null);
                scene.yaw = yaw;
                scene.definition = packet.definition();
                scene.sync(packet);
                PLAYING.put(packet.id(), scene);
                rebuild();
            } else {
                var scene = PLAYING.get(packet.id());
                if (scene != null) scene.sync(packet);
            }
        } catch (IllegalArgumentException invalid) {
            if (PLAYING.remove(packet.id()) != null) rebuild();
            LOGGER.warn("VicColor rejected invalid effect state for #{}", packet.id());
        }
    }

    /** Private editing is local state only. There is intentionally no serverbound VFX payload. */
    public static void preview(FxScene scene) {
        if (scene != null && !scene.local) throw new IllegalArgumentException("preview");
        preview = scene;
        rebuild();
    }

    public static void clearWorld() {
        PLAYING.clear();
        rebuild();
    }

    public static void disconnect() {
        FxFrameLog.finish();
        FxPreviewCommands.cancel();
        resetLevel();
    }

    public static void resetLevel() {
        preview = null;
        clearWorld();
        FxRenderer.clearCache();
    }

    private static void rebuild() {
        scenes = PLAYING.values().toArray(new FxScene[PLAYING.size() + (preview == null ? 0 : 1)]);
        Map<FxProject, FxScene> first = new IdentityHashMap<>();
        for (FxScene scene : PLAYING.values()) scene.shareSamples(first.putIfAbsent(scene.project, scene));
        if (preview != null) scenes[scenes.length - 1] = preview;
    }

    static FxScene[] scenes() { return scenes; }
    public static int worldCount() { return PLAYING.size(); }
    public static FxScene preview() { return preview; }
}
