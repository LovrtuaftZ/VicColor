// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/** 色度块客户端事件：中键颜色编辑器（MC 26.1 替代已移除的 {@code Minecraft#pickBlock}）。 */
public final class ChromaBlockClientEvents {

    private ChromaBlockClientEvents() {}

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(ChromaBlockClientEvents::onStartClientTick);
        ChromaBlockIrisWorldRenderer.register();
    }

    private static void onStartClientTick(Minecraft client) {
        if (!ChromaBlockMiddleClickHandler.shouldInterceptPickItem(client)) {
            return;
        }
        if (client.options.keyPickItem.consumeClick()) {
            ChromaBlockMiddleClickHandler.openHeldItemEditor();
        }
    }
}
