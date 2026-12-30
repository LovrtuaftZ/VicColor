// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Translation and clickable examples shared between command help and the client. */
public final class FxText {
    private FxText() {}

    public static MutableComponent msg(String key, Object... args) {
        return Component.translatable("vfx.viccolor." + key, args);
    }

    public static MutableComponent error(FxError error) {
        return error(error, Component.literal(shorten(error.key())));
    }

    static MutableComponent error(FxError error, MutableComponent label) {
        return label.append(" · ").append(
                msg("error." + error.code(), error.details().stream().map(FxText::shorten).toArray()));
    }

    private static String shorten(String value) {
        return value.length() <= 180 ? value : value.substring(0, 177) + "…";
    }

    public static MutableComponent link(String label, String command) {
        return Component.literal(label).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command)));
    }
}
