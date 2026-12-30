// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.debug;

import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** 屏幕叠加：实时 VicColor 粒子存活数与上一帧绘制路径。 */
public final class VicParticlePerfHud {

    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("viccolor", "particle_perf");
    private static final int TEXT_COLOR = 0xE0E0E0;

    private VicParticlePerfHud() {}

    public static void register() {
        HudElementRegistry.addLast(HUD_ID, VicParticlePerfHud::onHudRender);
    }

    public static boolean shouldShow(Minecraft mc) {
        if (mc.level == null || mc.options.hideGui) {
            return false;
        }
        if (VicGpuComputeConfig.showParticleHud()) {
            return true;
        }
        return VicGpuComputeConfig.debug() && mc.gui.getDebugOverlay().showDebugScreen();
    }

    public static List<String> currentLines() {
        return VicParticleStats.formatLines(VicParticleStats.collect());
    }

    private static void onHudRender(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!shouldShow(mc)) {
            return;
        }
        Font font = mc.font;
        List<String> lines = currentLines();
        int x = 2;
        int y = mc.gui.getDebugOverlay().showDebugScreen() ? 90 : 2;
        for (String line : lines) {
            graphics.text(font, line, x, y, TEXT_COLOR, true);
            y += font.lineHeight + 1;
        }
    }
}
