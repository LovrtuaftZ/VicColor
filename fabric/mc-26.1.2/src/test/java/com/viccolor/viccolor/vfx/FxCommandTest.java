// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.viccolor.viccolor.vicparticle.VicParticleTestSupport;
import io.netty.buffer.Unpooled;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

public class FxCommandTest extends VicParticleTestSupport {
    private static final FxLibrary TEST = new FxLibrary(Path.of("vfx-test"));

    @Test public void concertsAreAtomicWithinBothBudgetsAndRotateEveryCue() throws Exception {
        parse("show");
        for (var show : FxShow.values()) {
            assertTrue(complete("show ").contains("particlevic show " + show.id()));
            parse("show " + show.id());
            parse("show " + show.id() + " at ~ ~1 ~100 tag=opening");
            String tag = FxRequest.showTag(show, FxOptions.read("tag=opening"));
            assertEquals(show.defaultTag(),FxRequest.showTag(show,FxOptions.read("")));
            assertThrows(FxError.class, () -> FxRequest.showTag(show, FxOptions.read("bad=3")));
            var first = show.arrange(TEST, Vec3.ZERO, 0, tag);
            var rotated = show.arrange(TEST, Vec3.ZERO, 90, tag);
            int peak = 0, fields = 0, duration = 0;
            for (int i=0; i<first.size(); i++) {
                var cue = first.get(i);
                var p = cue.request().project();
                assertEquals("opening", cue.request().tag());
                assertEquals(4, p.formatVersion());
                assertEquals(p, FxDocument.read(cue.request().definition()).project());
                assertEquals(-cue.position().z, rotated.get(i).position().x, 1e-8);
                assertEquals(cue.position().x, rotated.get(i).position().z, 1e-8);
                assertEquals(90, rotated.get(i).yaw(), 0);
                peak += p.peak();
                fields += p.fieldPoints();
                duration = Math.max(duration, p.duration());
            }
            System.out.println(show.id() + " cost " + peak + " points " + fields + " ticks " + duration);
            FxServer.checkBudget(peak,fields);
            assertEquals(show.size(), first.size());
        }
        assertThrows(FxError.class, () -> FxServer.checkBudget(0,FxServer.MAX_FIELDS+1));
        assertThrows(FxError.class, () -> FxServer.checkBudget(FxServer.MAX_TOTAL+1,0));
    }

    @Test public void everyBuiltinCompletesByShortNameAndExportsAPlayableCommand() throws Exception {
        for (var item : FxLibrary.CATALOG) {
            assertTrue(item.id(), complete("play " + item.name()).contains("particlevic play " + item.id()));
            var project = TEST.open(item.id()).document().project();
            var context = parse("play " + item.id() + " at " + FxViewport.front(project));
            var request = FxCommands.read(context, () -> TEST);
            assertEquals(item.id(), project, FxDocument.read(request.definition()).project());
        }
    }

    @Test public void recommendedCommandsAndRawPositionsUseOneValidator() throws Exception {
        for (FxTemplate t : FxTemplate.values()) {
            parse("help " + t.id());
            var context = parse(t.example().substring("/particlevic ".length()));
            FxRequest request = FxCommands.read(context, () -> TEST);
            assertEquals(t, request.project().layers().getFirst().spec().template());
            assertEquals(request.project(), FxDocument.read(request.definition()).project());
        }
        var ctx = parse("play studio:blue_burst at ~ ~1 ~ tag=\"opening 1\"");
        assertEquals("opening 1", FxCommands.read(ctx, () -> TEST).tag());
        parse("play ring at ^ ^ ^3");
        parse("help trail");
        parse("list");
        for (var op : List.of("stop tag=opening", "pause id=1", "resume tag=opening", "seek time=37t id=1")) parse(op);
        var unavailable = Commands.createCompilationContext(PermissionSet.NO_PERMISSIONS);
        assertNull(COMMANDS.parse("particlevic play ring", unavailable).getContext().getCommand());
    }

    @Test public void executionErrorsCarryTheOriginalWordAndCursor() {
        String command = "play burst at ~ ~1 ~ life=2s speeed=3";
        var bad = parse(command);
        CommandSyntaxException failure = assertThrows(CommandSyntaxException.class, () -> FxCommands.read(bad, () -> TEST));
        assertEquals(bad.getInput().indexOf("speeed"), failure.getCursor());
        assertTrue(failure.getRawMessage().getString().contains("speeed=3"));
        var invalid = parse("play ring life=2s fade=3s");
        assertEquals(invalid.getInput().indexOf("fade"), assertThrows(CommandSyntaxException.class,
                () -> FxCommands.read(invalid, () -> TEST)).getCursor());
        var duplicate = parse("play burst seed=1 seed=7");
        assertEquals(duplicate.getInput().lastIndexOf("seed"), assertThrows(CommandSyntaxException.class,
                () -> FxCommands.read(duplicate, () -> TEST)).getCursor());
        var missing = parse("play studio:missing");
        assertThrows(CommandSyntaxException.class, () -> FxCommands.read(missing, () -> TEST));
    }

    private static List<String> complete(String tail) {
        String command = "particlevic " + tail;
        return COMMANDS.getCompletionSuggestions(COMMANDS.parse(command, source)).join()
                .getList().stream().map(s -> s.apply(command)).toList();
    }

    @Test public void completionsSkipUsedAndInactiveOptionsWithExactOffsets() {
        assertTrue(complete("play b").contains("particlevic play burst"));
        assertTrue(complete("play burst seed=7 sp").contains("particlevic play burst seed=7 speed="));
        assertFalse(complete("play burst speed=3 ").stream().anyMatch(s -> s.endsWith("speed=")));
        assertFalse(complete("play ring ").stream().anyMatch(s -> s.endsWith("direction=")));
        assertTrue(complete("play ring reveal=1s dir").stream().anyMatch(s -> s.endsWith("direction=")));
        assertFalse(complete("play ring material=rod ").stream().anyMatch(s -> s.endsWith("glow=")));
        assertTrue(complete("play ring at ~ ~ ~ plane=x").stream().anyMatch(s -> s.endsWith("plane=xy")));
        assertTrue(complete("play burst tag=\"a b\" life=4").stream().anyMatch(s -> s.endsWith("life=4t")));
        assertTrue(complete("play studio:bl").contains("particlevic play studio:blue_burst"));
    }

    @Test public void placementAndUnitCompletionsAreUniqueAndUsable() {
        for (String type : List.of("ring", "studio:blue_burst")) {
            for (String suffix : List.of(" ", " a")) {
                assertEquals(1, complete("play " + type + suffix).stream().filter(s -> s.endsWith(" at")).count());
            }
            assertFalse(complete("play " + type + " at ~ ~ ~ ").stream().anyMatch(s -> s.endsWith(" at")));
        }
        assertEquals(List.of("particlevic play burst life=2s fade=3t"), complete("play burst life=2s fade=3"));
        assertEquals(List.of("particlevic play burst fade=.3s"), complete("play burst fade=.3"));
        assertEquals(List.of("particlevic play ring life=1s reveal=1t"), complete("play ring life=1s reveal=1"));
        for (String prefix : List.of("play burst streak=6t material=", "play burst tag=ok glow=1 material=")) {
            assertEquals(List.of("glass", "light", "mist", "neon").stream()
                    .map(m -> "particlevic " + prefix + m).toList(), complete(prefix));
        }
        assertTrue(complete("play burst material=").stream().anyMatch(s -> s.endsWith("material=rod")));
        assertTrue(complete("play fountain rate=1 emit=1").stream().noneMatch(s -> s.endsWith("1t")));
        assertEquals(1, complete("play ring life=4").stream().filter(s -> s.endsWith("4s")).count());
    }

    @Test public void seekSuggestsOnlyRepresentableTimesAndRespectsQuoting() {
        var options = complete("seek tag=\"开 场\" time=35");
        assertTrue(options.contains("particlevic seek tag=\"开 场\" time=35t"));
        assertTrue(options.contains("particlevic seek tag=\"开 场\" time=35s"));
        assertEquals(List.of("particlevic seek id=1 time=.05s"), complete("seek id=1 time=.05"));
        assertTrue(complete("seek id=1 time=.03").isEmpty());
        assertEquals(List.of("particlevic seek id=1 time=7200t"), complete("seek id=1 time=7200"));
        assertTrue(complete("seek id=1 time=7201").isEmpty());
        assertTrue(complete("stop id=1 time=5").isEmpty());
    }

    @Test public void selectionAndContentPinsAreExplicit() {
        var seek = FxRequest.control(FxRequest.Action.SEEK, FxOptions.read("time=1.85s tag=opening"));
        assertEquals(37, seek.tick());
        assertTrue(seek.matches(1, "opening"));
        assertFalse(seek.matches(1, "else"));
        for (String args : List.of("", "id=1 tag=a", "id=0", "tag=a time=1s", "tag=*")) {
            assertThrows(FxError.class, () -> FxRequest.control(FxRequest.Action.STOP, FxOptions.read(args)));
        }
        String id = "studio:blue_burst";
        FxDocument doc = TEST.open(id).document();
        FxRequest p = FxRequest.play(id, FxOptions.read("hash=" + doc.digest().substring(0, 12)), () -> TEST);
        assertEquals(doc.project(), p.project());
        assertThrows(FxError.class, () -> FxRequest.play(id, FxOptions.read("hash=000000000000"), () -> TEST));
        assertThrows(FxError.class, () -> FxRequest.play(id, FxOptions.read("speed=0"), () -> TEST));
    }

    @Test public void boundedNetworkPacketsRoundTripWithoutResidualBytes() {
        var world = Identifier.parse("minecraft:overworld");
        var doc = TEST.open("studio:comet").document();
        var marks = List.of(new FxPayload.Mark(0, 12, 1, 2, 3, .025));
        for (var kind : FxPayload.Kind.values()) {
            boolean start = kind == FxPayload.Kind.START;
            FxPayload packet = kind == FxPayload.Kind.STOP ? FxPayload.stop(world, 2)
                    : new FxPayload(kind, world, 2, 123456L, 12, false,
                    start ? new Vec3(20.5, 64, 12) : Vec3.ZERO, start ? doc.canonical() : "", marks);
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                FxPayload.CODEC.encode(buf, packet);
                assertEquals(packet, FxPayload.CODEC.decode(buf));
                assertEquals(0, buf.readableBytes());
                var v4 = new FxPayload.V4(packet, 77);
                assertEquals(start ? 77 : 0, v4.yaw(), 0);
                FxPayload.V4.CODEC.encode(buf, v4);
                assertEquals(v4, FxPayload.V4.CODEC.decode(buf));
                assertThrows(IllegalArgumentException.class, () -> new FxPayload.V4(packet, Float.NaN));
                assertEquals(0, buf.readableBytes());
            } finally { buf.release(); }
        }
    }
}
