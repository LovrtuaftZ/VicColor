// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import com.viccolor.viccolor.vfx.ScriptConsentScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Only the local player can answer. Network packets can request a reload, never an approval. */
public final class ScriptConsentClient {
    private static ScriptConsent.Request displayed;

    private ScriptConsentClient() {}

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        ScriptManager manager = ScriptManager.getInstance();
        ScriptConsent local = manager.consent();
        ScriptConsent.Request request = local.next();
        if (mc.screen instanceof ScriptConsentScreen && displayed != request) {
            mc.setScreen(null);
            displayed = null;
        }
        if (mc.screen != null || !manager.isAvailable() || request == null) return;
        displayed = request;
        mc.setScreen(new ScriptConsentScreen(request.id() + ".py", request.digest().substring(0, 12),
                (allow, remember) -> {
                    displayed = null;
                    mc.setScreen(null);
                    if (mc.level == null || mc.player == null || manager.consent() != local || local.next() != request) {
                        return;
                    }
                    boolean saved = local.answer(request, allow, remember);
                    if (!saved && remember) message(mc, "write_error");
                    // Resolve again on the worker. Edited files need a new decision, even with identical mtime.
                    manager.preloadEffectAsync(request.id());
                }));
    }

    public static int reset() {
        Minecraft mc = Minecraft.getInstance();
        ScriptManager manager = ScriptManager.getInstance();
        manager.shutdown();
        ScriptEmitterManager.getInstance().clearAll();
        RefreshParticleStore.getInstance().clear();
        boolean cleared = manager.consent().forgetAll();
        message(mc, cleared ? "cleared" : "reset_error");
        if (mc.level != null) manager.startWarmupAsync(manager::preloadAllEffectsAsync);
        return cleared ? 1 : 0;
    }

    private static void message(Minecraft mc, String key) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable("vfx.viccolor.consent." + key), false);
        }
    }
}
