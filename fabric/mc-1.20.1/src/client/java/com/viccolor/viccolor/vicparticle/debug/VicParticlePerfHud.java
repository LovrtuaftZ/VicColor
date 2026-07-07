package com.viccolor.viccolor.vicparticle.debug;

import com.viccolor.viccolor.vicparticle.gpu.VicGpuComputeConfig;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** 屏幕叠加：实时 VicColor 粒子存活数与上一帧绘制路径。 */
public final class VicParticlePerfHud {

    private static final int TEXT_COLOR = 0xE0E0E0;

    private VicParticlePerfHud() {}

    public static void register() {
        HudRenderCallback.EVENT.register(VicParticlePerfHud::onHudRender);
    }

    public static boolean shouldShow(Minecraft mc) {
        if (mc.level == null || mc.options.hideGui) {
            return false;
        }
        if (VicGpuComputeConfig.showParticleHud()) {
            return true;
        }
        return VicGpuComputeConfig.debug() && mc.options.renderDebug;
    }

    public static List<String> currentLines() {
        return VicParticleStats.formatLines(VicParticleStats.collect());
    }

    private static void onHudRender(GuiGraphics graphics, float tickDelta) {
        Minecraft mc = Minecraft.getInstance();
        if (!shouldShow(mc)) {
            return;
        }
        Font font = mc.font;
        List<String> lines = currentLines();
        int x = 2;
        int y = mc.options.renderDebug ? 90 : 2;
        for (String line : lines) {
            graphics.drawString(font, line, x, y, TEXT_COLOR, true);
            y += font.lineHeight + 1;
        }
    }
}
