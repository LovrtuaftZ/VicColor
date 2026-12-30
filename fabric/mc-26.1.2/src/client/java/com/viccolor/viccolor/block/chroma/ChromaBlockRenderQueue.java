// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.block.chroma;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/** 待世界 pass 补绘的色度块（BER submit 仅入队，实际绘制见 {@link ChromaBlockIrisWorldRenderer}）。 */
final class ChromaBlockRenderQueue {

    private static final List<PendingCube> PENDING = new ArrayList<>();

    private ChromaBlockRenderQueue() {}

    static void beginFrame() {
        PENDING.clear();
    }

    static void enqueue(BlockPos pos, float red, float green, float blue) {
        if (pos == null) {
            return;
        }
        PENDING.add(new PendingCube(pos.getX(), pos.getY(), pos.getZ(), red, green, blue));
    }

    static List<PendingCube> drain() {
        return List.copyOf(PENDING);
    }

    record PendingCube(int x, int y, int z, float red, float green, float blue) {}
}
