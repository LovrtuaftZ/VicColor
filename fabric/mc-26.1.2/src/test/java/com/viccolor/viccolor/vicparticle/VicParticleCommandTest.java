// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import static org.junit.Assert.*;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.viccolor.viccolor.preset.ParticlePresetManager;
import com.viccolor.viccolor.preset.VicColorPreset;
import com.viccolor.viccolor.vicparticle.VicParticleNetworkMessages.VicParticlePresetReloadPacket;
import com.viccolor.viccolor.vicparticle.command.*;
import io.netty.buffer.Unpooled;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.Test;

public class VicParticleCommandTest extends VicParticleTestSupport {
    // Concatenated default full-command packets captured before the 26.1.2 parser changes.
    private static final String FULL_COMMAND_HASH =
            "72e15f380cdca57bb2b83f60fded4c31a8063eafd1c8bbf24ec87984642ba6d9";

    private static byte[] wire(Record packet) throws Exception {
        var cls = packet.getClass();
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            cls.getMethod("encode", cls, FriendlyByteBuf.class).invoke(null, packet, buf);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.getBytes(0, bytes);
            assertEquals(packet, cls.getMethod("decode", FriendlyByteBuf.class).invoke(null, buf));
            assertEquals(0, buf.readableBytes());
            return bytes;
        } finally {
            buf.release();
        }
    }

    @Test
    public void allStyleExamplesPreservePackets() throws Exception {
        int count = 0;
        var hash = MessageDigest.getInstance("SHA-256");
        for (var category : VicParticleAssetCategory.values()) {
            for (var style : VicParticleAssetDefinitions.substylesOf(category)) {
                String command = fullExample(style, "default 1 0 0 -");
                var full = parse(command);
                assertTrue(command, VicParticleCommandArgs.has(full, "particle"));
                byte[] bytes = wire(compile(style, full));
                hash.update(bytes);
                String shortcut = VicParticleAuthorCommands.shortExample(style).substring("particlevic ".length());
                var shortCtx = parse(shortcut);
                assertFalse(shortcut, VicParticleCommandArgs.has(shortCtx, "particle"));
                assertArrayEquals(shortcut, bytes, wire(compile(style, shortCtx)));
                String name = category.id() + " " + style.id();
                parse("help " + name);
                reject(name + " invalid:particle ~ ~ ~ |#| invalid syntax");
                if (!shortcut.equals(name)) {
                    for (String prefix : List.of("end_rod -", "- -", "minecraft:end_rod -")) {
                        String alternate = command.replaceFirst("minecraft:end_rod ~ ~1? ~", prefix);
                        assertNotEquals(command, alternate);
                        var context = parse(alternate);
                        assertTrue(alternate, VicParticleCommandArgs.has(context, "particle"));
                        assertArrayEquals(alternate, bytes, wire(compile(style, context)));
                    }
                }
                count++;
            }
        }
        assertEquals(50, count);
        assertEquals(FULL_COMMAND_HASH, HexFormat.of().formatHex(hash.digest()));
    }

    private static void value(String tail, String key, Object expected) {
        assertEquals(tail, expected, parse(tail).getArgument(key, Object.class));
    }

    private static void reject(String tail) {
        var p = COMMANDS.parse("particlevic " + tail, source);
        assertTrue(tail, p.getReader().canRead() || p.getContext().getCommand() == null);
    }

    @Test
    public void distinguishResourcesFromExplicitParticles() {
        value("hud text hello", "textContent", "hello");
        value("hud text flame", "textContent", "flame");
        value("hud text minecraft:flame", "textContent", "minecraft:flame");
        value("hud text \"flame\" - 123", "textContent", "flame");
        value("hud text 你好", "textContent", "你好");
        value("hud text \"你 好！\"", "textContent", "你 好！");
        value("hud text 'a b'", "textContent", "a b");
        value("hud text \"a\\nb\"", "textContent", "a\nb");
        value("hud text \"-\"", "textContent", "-");
        value("hud text - - 123", "textContent", "123");
        value("hud text - - -", "textContent", "-");
        value("hud text flame - 123", "textContent", "123");
        value("hud text flame ~ ~1 ~ 123", "textContent", "123");
        value("hud text flame 1 2 3 123", "textContent", "123");
        value("hud text flame 1 2 3 123", "particle", Identifier.parse("minecraft:flame"));
        value("hud text 文字 - 45", "facingYaw", 45d);
        value("hud text \"Hello World\" \"My Font\" 45", "font", "My Font");
        value("hud damage_number 123", "number", 123d);
        value("hud damage_number -12.5", "number", -12.5d);
        value("hud damage_number - - 123", "number", 123d);
        value("hud damage_number flame - 123", "number", 123d);
        value("image sequence viccolor:demo", "sequenceId", "viccolor:demo");
        value("image sequence 套件", "sequenceId", "套件");
        value("image sequence \"片段 01\" 24 1", "sequenceId", "片段 01");
        value("image sequence - - - 2 - - - demo 24 1", "scale", 2d);
        value("image sequence end_rod ~ ~ ~ - 2 - - - demo 24 1", "sequenceId", "demo");
        value("image sequence foo:bar/path", "sequenceId", "foo:bar/path");
        value("image sprite \"星 星.png\"", "imageFile", "星 星.png");
        value("model static flame", "modelFile", "flame");
        value("model static dragon 1 0", "modelFile", "dragon");
        value("model static - - - - - - - dragon", "modelFile", "dragon");
        value("pointcloud file cloud", "pointcloudFile", "cloud");
        value("pointcloud file - - - - - - - cloud", "pointcloudFile", "cloud");
        value("legacy shape minecraft:end_rod ~ ~1 ~ 400 1 0 6.28 64 t_sample sin(t_sample) 0 default - -", "exprGlobalScale", "-");
    }

    @Test
    public void rejectInvalidOrAmbiguousInputs() {
        for (String command : List.of(
        "image sequence -", "image sequence - -", "image sequence scale 2 demo 24 1",
        "image sequence :demo", "image sequence bad:", "image sequence ../x", "image sequence \"\"",
        "model static -", "pointcloud file -", "image sprite -", "hud text -", "hud text - -", "hud text \"\"", "hud text \"   \"",
        "hud text flame ~", "hud text flame ^", "hud text fake:ghost - 123", "hud text flame -", "hud damage_number -", "hud damage_number xyz", "hud text minecraft:dust - 123",
        "orbit circle minecraft:dust", "orbit circle invalid:xyz", "orbit circle default 1 20 0 80",
        "legacy shape minecraft:dust ~ ~1 ~", "shape invalid:xyz ~ ~ ~",
        "image sequence fake 24 not_a_loop"
        )) reject(command);
    }

    @Test
    public void colorBundleLeavesSeparatorsIntact() throws Exception {
        for (String tail : List.of("default - -", "default drawDuration:10 -",
                "1|0|0|1|_|_|_|_ -", "default drawDuration:55 - -")) {
            var reader = new StringReader(tail);
            var bundle = VicParticleColorBundles.parseShapeGreedy(reader);
            assertEquals(tail, ' ', reader.peek());
            assertEquals(tail, tail.contains(":55") ? 55 : tail.contains(":10") ? 10 : 0, bundle.drawDuration());
        }
        for (String tail : List.of("default drawDuration:0", "default drawDuration:99999999999",
                "defaultdrawDuration:1", "1|1|1|1")) {
            assertThrows(tail, CommandSyntaxException.class, () -> VicParticleColorBundles.parseShape(tail));
        }
        for (var example : VicParticlePrefixShapeColorBundleArgumentType.prefixShapeBundle().getExamples()) {
            var channels = VicParticleColorBundles.parseShape(example);
            var b = new VicParticleBindings();
            assertTrue(example, VicParticleCompiledFormula.compileColor(channels[3]).evalColorChannel(b)
                    * VicParticleCompiledFormula.compileColor(channels[7]).evalColorChannel(b) > 0);
        }
    }

    private static void errorAtArgumentStart(ArgumentType<?> arg, String word) {
        var reader = new StringReader("  " + word);
        reader.setCursor(2);
        var error = assertThrows(CommandSyntaxException.class, () -> arg.parse(reader));
        assertEquals(word, 2, error.getCursor());
    }

    @Test
    public void suggestedParticleAndFileNamesRoundTrip() throws Exception {
        var particle = VicParticleParticleArgumentType.particle();
        var list = particle.listSuggestions(null, new SuggestionsBuilder("", 0)).join().getList();
        long count = BuiltInRegistries.PARTICLE_TYPE.stream().filter(SimpleParticleType.class::isInstance).count();
        assertEquals(count + 1, list.size());
        for (var item : list) {
            var reader = new StringReader(item.getText());
            particle.parse(reader);
            assertFalse(reader.canRead());
        }
        assertTrue(particle.listSuggestions(null, new SuggestionsBuilder("fla", 0)).join().getList().stream()
                .anyMatch(item -> item.getText().equals("minecraft:flame")));
        errorAtArgumentStart(particle, "minecraft:dust");
        errorAtArgumentStart(particle, "fake:ghost");
        var files = VicParticleConfigFileSuggestions.suggestIds(new SuggestionsBuilder("", 0), null,
                List.of("my star.png", "自定义.png", "normal.png", "x".repeat(129), "invalid?.png", "can't st.png"),
                VicParticleImageArgumentType.imageFile()).join().getList();
        assertEquals(4, files.size());
        for (var item : files) {
            var reader = new StringReader(item.getText());
            VicParticleImageArgumentType.imageFile().parse(reader);
            assertFalse(item.getText(), reader.canRead());
        }
    }

    @Test
    public void enforceFieldLengthsBeforeEncoding() throws Exception {
        for (var file : List.of(VicParticleModelArgumentType.modelFile(), VicParticleImageArgumentType.imageFile(),
                VicParticlePointcloudArgumentType.pointcloudFile())) {
            errorAtArgumentStart(file, "x".repeat(129));
            assertEquals(128, file.parse(new StringReader("x".repeat(128))).length());
        }
        errorAtArgumentStart(VicParticleTextArgumentType.text(), "x".repeat(513));
        errorAtArgumentStart(VicParticleTextArgumentType.text(), "\"\\n" + "x".repeat(512) + "\"");
        errorAtArgumentStart(VicParticleFontArgumentType.font(), "x".repeat(65));
        errorAtArgumentStart(VicParticleSequenceArgumentType.sequenceId(), "x".repeat(2049));
        assertEquals(512, VicParticleTextArgumentType.text().parse(new StringReader("\"\\n" + "x".repeat(511) + "\"")).length());
    }

    @Test
    public void presetPlayRejectsCommandsThatDoNotSpawnParticles() {
        var manager = ParticlePresetManager.getInstance();
        var original = manager.getAllPresets();
        try {
            for (String command : List.of("/say example", "/particlevic clear", "/particlevic preset reload",
                    "/particlevic preset play loop", "/particlevic help orbit",
                    "/particlevic orbit circle\nparticlevic clear", "//particlevic orbit circle")) {
                var preset = new VicColorPreset("loop", command, "pulse", "minecraft:end_rod", false);
                manager.replaceAllFromServer(List.of(preset));
                assertThrows(command, CommandSyntaxException.class,
                        () -> COMMANDS.execute("particlevic preset play loop", source));
            }
        } finally {
            manager.replaceAllFromServer(original);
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
            manager.replaceAllFromServer(VicParticlePresetReloadPacket.pages(List.of()).getFirst().presets());
            assertTrue(manager.getAllPresets().isEmpty());
        } finally {
            manager.replaceAllFromServer(original);
        }
    }

    @Test
    public void builtinPresetsAndLargeCommandsSurviveReload() {
        var manager = ParticlePresetManager.getInstance();
        manager.loadBuiltinPresets();
        assertEquals(2, manager.getBuiltinCount());
        for (var preset : manager.getAllPresets()) {
            assertTrue(preset.getCommand().startsWith("/particlevic legacy "));
            parse(preset.getCommand().substring("/particlevic ".length()));
            parse("preset play " + preset.getName());
        }
        String xyz = "1+0".repeat(400);
        String tail = "legacy shape minecraft:end_rod ~ ~1 ~ 30 1 0 1 16 " + (xyz + " ").repeat(3) + "default";
        parse(tail);
        var saved = new VicColorPreset("长表达式", "/particlevic " + tail, "pulse", "minecraft:end_rod", false);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            VicParticlePresetReloadPacket.encode(new VicParticlePresetReloadPacket(List.of(saved)), buf);
            var read = VicParticlePresetReloadPacket.decode(buf).presets().getFirst();
            assertEquals(saved.getCommand(), read.getCommand());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }
}
