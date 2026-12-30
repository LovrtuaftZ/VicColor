// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FxDraft1201Test {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private FxLibrary library() { return new FxLibrary(temp.getRoot().toPath()); }

    private static FxDocument doc(FxTemplate t, String values) {
        return new FxDocument(FxProject.single(FxSpec.of(t, values)));
    }

    private FxProject resolve(String command) throws CommandSyntaxException {
        return resolve(command, library());
    }

    // Parse exactly the branch that both loaders attach, without a server or command execution.
    static FxProject resolve(String command, FxLibrary files) throws CommandSyntaxException {
        assertTrue(command, command.startsWith("/particlevic "));
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var root = Commands.literal("particlevic");
        FxCommands.attach(root);
        dispatcher.register(root);
        String input = command.substring(1);
        var parsed = dispatcher.parse(input, null);
        assertFalse(input + " at " + parsed.getReader().getCursor(), parsed.getReader().canRead());
        var context = parsed.getContext().build(input);
        assertNotNull(input, context.getCommand());
        return FxCommands.read(context, () -> files).project();
    }

    @Test public void invalidInputFreezesTheLastFrameAndCanBeRepairedOrUndone() {
        FxDraft draft = new FxDraft(doc(FxTemplate.BURST, "seed=12"), null);
        assertFalse(draft.dirty());
        draft.clock().pause(0, true);
        draft.clock().seek(0, 20);
        var initial = draft.scene();
        var frame = initial.layers.get(0).sample(20);
        assertFalse(draft.edit("fade", "3s"));
        assertSame(initial, draft.scene());
        assertSame(frame, initial.layers.get(0).sample(20));
        assertEquals(20, draft.clock().at(300), 0);
        assertEquals("3s", draft.input("fade"));
        assertThrows(FxError.class, () -> draft.command(""));
        assertThrows(FxError.class, () -> draft.save(library(), "local:test", null));
        assertTrue(draft.edit("fade", ".3s"));
        assertTrue(draft.clock().paused());
        assertEquals(20, draft.clock().at(300), 0);
        assertTrue(draft.dirty());
        draft.endGesture();
        assertFalse(draft.edit("color", "#bb"));
        draft.undo();
        assertNull(draft.error());
        assertEquals(6, draft.layer().spec().ticks("fade"));
        draft.undo();
        assertFalse(draft.dirty());
        draft.redo();
        assertTrue(draft.dirty());
        draft.clock().pause(FxScene.localTime(), false);
        assertFalse(draft.edit("speed", "-"));
        assertTrue(draft.clock().paused());
        draft.resetInvalid();
        assertFalse(draft.clock().paused());
    }

    @Test public void aSliderDragIsOneUndoStepAndRecomputesTheCopiedPlacement() throws Exception {
        var draft = new FxDraft(doc(FxTemplate.RIFT, ""), null);
        String before = FxViewport.front(draft.project());
        for (String radius : new String[]{"3", "4", "5.75", "8.172"}) assertTrue(draft.edit("radius", radius));
        draft.endGesture();
        Locale current = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            String after = FxViewport.front(draft.project());
            assertFalse(after.contains(","));
            assertTrue(Double.parseDouble(after.split(" ")[2].substring(1)) > 16);
            assertEquals(draft.project(), resolve(draft.command(after)));
            assertTrue(draft.command("1.500 -58.100 3.000").contains(" at 1.500 -58.100 3.000 radius="));
            assertFalse(draft.command("").contains(" at "));
            draft.undo();
            assertEquals(before, FxViewport.front(draft.project()));
            assertFalse(draft.canUndo());
            draft.redo();
            assertEquals(after, FxViewport.front(draft.project()));
        } finally { Locale.setDefault(current); }
    }

    @Test public void layerOperationsAndExplicitOverwriteRetainDocumentLineage() throws Exception {
        FxLibrary files = library();
        var draft = new FxDraft(doc(FxTemplate.RIFT, ""), null);
        draft.add(FxTemplate.RING);
        draft.delay(10);
        draft.move(-1);
        assertEquals("ring1", draft.layer().id());
        assertEquals(0, draft.index());
        assertEquals(10, draft.layer().start());
        assertEquals("save_first", assertThrows(FxError.class, () -> draft.command("")).code());
        draft.save(files, "local:mixed", null);
        String first = draft.command("^ ^2 ^7");
        assertTrue(first.startsWith("/particlevic play local:mixed at ^ ^2 ^7 hash="));
        assertEquals(draft.project(), resolve(first));
        String revision = files.open("local:mixed").revision();
        draft.remove();
        assertEquals(1, draft.project().layers().size());
        draft.undo();
        assertFalse(draft.dirty());
        draft.edit("radius", "2.7");
        assertThrows(FxError.class, () -> draft.command(""));
        assertEquals("exists", assertThrows(FxError.class, () -> draft.save(files, "local:mixed", null)).code());
        draft.save(files, "local:mixed", revision);
        assertFalse(draft.dirty());
        String next = draft.command("");
        assertNotEquals(first, next);
        assertEquals(draft.project(), resolve(next));
        assertThrows(com.mojang.brigadier.exceptions.CommandSyntaxException.class, () -> resolve(first));
        draft.undo();
        assertTrue(draft.dirty());
        draft.redo();
        assertFalse(draft.dirty());
        draft.load(doc(FxTemplate.FOUNTAIN, ""), null);
        assertFalse(draft.dirty());
        draft.undo();
        assertEquals(next, draft.command(""));
        draft.save(files, "local:copy", null);
        draft.undo();
        assertEquals("local:copy", draft.project().id());
        assertTrue(draft.dirty());
    }

    @Test public void anExternalEditCannotBeConfirmedAwayAsTheUsersOwnRevision() throws Exception {
        FxLibrary files = library();
        var draft = new FxDraft(doc(FxTemplate.RING, ""), null);
        draft.save(files, "local:disk", null);
        var file = temp.getRoot().toPath().resolve("local/disk.vfx.json");
        String other = Files.readString(file) + "\n";
        Files.writeString(file, other);
        String revisionNow = files.open("local:disk").revision();
        draft.edit("count", "120");
        assertEquals("changed", assertThrows(FxError.class, () -> draft.save(files, "local:disk", revisionNow)).code());
        assertEquals(other, Files.readString(file));
        assertTrue(draft.dirty());
    }

    @Test public void everyTemplateCanBeEditedSavedReopenedAndReplayed() throws Exception {
        var files = library();
        for (FxTemplate t : FxTemplate.values()) {
            var draft = new FxDraft(doc(t, ""), null);
            assertTrue(draft.edit("color", "#9Ab7eF9f"));
            String id = "local:example_" + t.id();
            draft.save(files, id, null);
            FxLibrary.Entry saved = files.open(id);
            var reopened = new FxDraft(saved.document(), saved);
            assertEquals(draft.project(), reopened.project());
            assertEquals(draft.layer().spec(), resolve(reopened.command("")).layers().get(0).spec());
            assertEquals(draft.command(""), reopened.command(""));
            assertEquals("#9AB7EF9F", reopened.input("color"));
        }
    }
}
