// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** 命令方块可逐刻重试。仅向本地玩家报告失败，并合并短时间内的重复提示。 */
final class VicParticleDiagnostics {
    private static final Map<String, Long> RECENT = new LinkedHashMap<>();

    private VicParticleDiagnostics() {}

    static void missing(String id, String directory) {
        report("resource_unavailable", id, directory);
    }

    static void report(String key, String id, String detail) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        mc.execute(() -> {
            if (mc.player == null) return;
            String fingerprint = key + '\n' + detail + '\n' + id;
            long now = System.nanoTime();
            Long last = RECENT.get(fingerprint);
            if (last != null && now - last < 5_000_000_000L) return;
            RECENT.put(fingerprint, now);
            if (RECENT.size() > 32) RECENT.remove(RECENT.keySet().iterator().next());
            mc.player.sendSystemMessage(Component.translatable(
                    "commands.viccolor.vicparticle." + key, id, detail).withStyle(ChatFormatting.YELLOW));
        });
    }
}
