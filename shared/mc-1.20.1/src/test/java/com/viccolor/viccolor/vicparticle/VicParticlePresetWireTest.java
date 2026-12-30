// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import static org.junit.Assert.*;

import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages.VicParticlePresetReloadPacket;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.Test;

/** Network contract shared by Forge and Fabric, without bootstrapping either game loader. */
public class VicParticlePresetWireTest {
    @Test
    public void oldManualRiseKeepsTheYFormulaWithoutChangingOtherCommands() {
        String text = "particlevic text minecraft:end_rod ~ ~1 ~ \"hello\" default 400 1 0.0625 1 0 1 default"
                + " drawDuration:1 - - ~ ~ ~ 0 0 0 0 0 0 ~ ~ ~ 0 0 0 0 0 0 1 0 0 0 0 0 0";
        String expr = "1.5*(1-pow(1-groupT/(groupT+60),3))";
        String bad = text + " - - " + expr + " - - - - -";
        String good = text + " - " + expr + " - - - -";
        for (String slash : List.of("", "/")) {
            for (String command : List.of(bad, good)) {
                assertEquals(slash + good, new VicColorPreset("rise", slash + command, "pulse", "minecraft:stone", false).getCommand());
            }
        }
        for (String other : List.of("say " + bad, text + " - - " + expr + " - - -", bad.replace("1.5*", "2.5*"))) {
            assertEquals(other, new VicColorPreset("x", other, "pulse", "minecraft:stone", false).getCommand());
        }
    }

    @Test
    public void rejectUnboundedPresetData() {
        String limit = "a".repeat(VicParticleNetworkMessages.MAX_PRESET_COMMAND);
        assertTrue(new VicColorPreset("long", limit, "pulse", "minecraft:stone", false).isValid());
        assertFalse(new VicColorPreset("long", limit + "b", "pulse", "minecraft:stone", false).isValid());
        assertFalse(new VicColorPreset("x".repeat(VicParticleNetworkMessages.MAX_EXPR + 1),
                "particlevic orbit circle", "pulse", "minecraft:stone", false).isValid());
        for (int count : new int[] {-1, 1, Integer.MAX_VALUE}) {
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buf.writeInt(count);
                assertThrows(io.netty.handler.codec.DecoderException.class, () -> VicParticlePresetReloadPacket.decode(buf));
            } finally {
                buf.release();
            }
        }
    }

    @Test
    public void largeUnicodeLibrariesSyncInBoundedOrderedPages() {
        var manager = ParticlePresetManager.getInstance();
        var original = manager.getAllPresets();
        var presets = java.util.stream.IntStream.range(0, 15).mapToObj(i -> new VicColorPreset(
                "测试预设 " + i, "星".repeat(VicParticleNetworkMessages.MAX_PRESET_COMMAND),
                "pulse", "minecraft:stone", false)).toList();
        var pages = VicParticlePresetReloadPacket.pages(presets);
        assertTrue(pages.size() > 1);
        try {
            for (int i = 0; i < pages.size(); i++) {
                var buffer = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    VicParticlePresetReloadPacket.encode(pages.get(i), buffer);
                    assertTrue(buffer.readableBytes() <= VicParticlePresetReloadPacket.PAGE_BYTES);
                    var read = VicParticlePresetReloadPacket.decode(buffer);
                    if (i == 0) manager.replaceAllFromServer(read.presets());
                    else manager.appendFromServer(read.presets());
                    assertEquals(0, buffer.readableBytes());
                } finally {
                    buffer.release();
                }
            }
            assertEquals(presets, manager.getAllPresets());
            manager.replaceAllFromServer(VicParticlePresetReloadPacket.pages(List.of()).get(0).presets());
            assertTrue(manager.getAllPresets().isEmpty());
        } finally {
            manager.replaceAllFromServer(original);
        }
    }
}
