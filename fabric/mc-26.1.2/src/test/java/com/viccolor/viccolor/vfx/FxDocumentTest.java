// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FxDocumentTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private FxLibrary library() { return new FxLibrary(temp.getRoot().toPath()); }

    @Test public void builtinsRoundTripAndShareTheSameCanonicalBurst() {
        for (String id : FxLibrary.BUILTINS) {
            FxDocument doc = library().open(id).document();
            assertEquals(id, doc.project().id());
            assertEquals(doc.project(), FxDocument.read(doc.saveText()).project());
            assertEquals(doc.digest(), FxDocument.read(doc.canonical()).digest());
            assertEquals(64, doc.digest().length());
            for (FxLayer layer : doc.project().layers()) new FxPlan(layer).sample(20);
            assertEquals("reserved", assertThrows(FxError.class, () -> library().save(doc, null)).code());
        }
        var burst = library().open("studio:blue_burst").document().project().layers().get(1);
        assertEquals(FxSpec.of(FxTemplate.BURST, "seed=7 fade=.3s count=200 life=40t"), burst.spec());
        assertTrue(burst.curves().isEmpty());
    }

    @Test public void editorRoundTripsUnknownExtensionsWithoutSendingThemToViewers() {
        String json = """
                {"version":1,"id":"local:sparks","seed":322,"extensions":{"label":"星火","meta":null},
                 "original":"particlevic ...","layers":[
                 {"id":"glitter","template":"viccolor:burst","params":{"count":32},
                  "x-optional":[true,4],"curves":{"opacity":[["0t",0],["2t",1],["1s",0.3]]}}]}
                """;
        FxDocument doc = FxDocument.read(json);
        assertFalse(doc.project().inline());
        assertEquals(322, doc.project().layers().getFirst().spec().seed());
        assertTrue(doc.saveText().contains("x-optional"));
        assertTrue(doc.saveText().contains("星火"));
        assertFalse(doc.canonical().contains("particlevic ..."));
        assertFalse(doc.canonical().contains("x-optional"));
        var copy = doc.edit(doc.project().named("local:copy"));
        assertTrue(copy.saveText().contains("meta"));
        assertEquals(copy.project(), FxDocument.read(copy.saveText()).project());
        assertEquals(copy.project(), FxDocument.read(copy.canonical()).project());
    }

    @Test public void diskWritesRequireExplicitUnchangedRevisionAndPreserveNewerVersions() throws IOException {
        FxDocument doc = new FxDocument(FxProject.single(FxSpec.of(FxTemplate.RIFT, "seed=583 color=#E385A3")));
        FxLibrary lib = library();
        var entry = lib.save(doc, null);
        Path file = temp.getRoot().toPath().resolve("local/rift.vfx.json");
        assertEquals(entry.revision(), lib.open("local:rift").revision());
        assertEquals(List.of("local:rift"), lib.names().stream().filter(s -> s.startsWith("local:")).toList());
        assertEquals("exists", assertThrows(FxError.class, () -> lib.save(doc, null)).code());
        Files.writeString(file, doc.saveText() + " ");
        assertEquals("changed", assertThrows(FxError.class, () -> lib.save(doc, entry.revision())).code());
        lib.save(doc, lib.open("local:rift").revision());
        String future = doc.saveText().replace("\"version\": 1", "\"version\": 8");
        Files.writeString(file, future);
        assertEquals("version", assertThrows(FxError.class, () -> lib.save(doc, FxDocument.digest(future))).code());
        assertEquals(future, Files.readString(file));
    }

    @Test public void boundedStrictDecodingAndFilenameRules() {
        String base = new FxDocument(FxProject.single(FxSpec.of(FxTemplate.BURST, ""))).canonical();
        for (String id : List.of("bad", "x:../test", "x:a/b", "CON:y", "local:com1", "x:.", "x:y:z", "a/b:c")) {
            assertThrows(id, FxError.class, () -> library().open(id));
        }
        for (String bad : List.of(base.replace("\"count\":200", "\"count\":200,\"count\":4"),
                base.replace("count", "coutn"), base.replace("viccolor:burst", "viccolor:missing"),
                base + "[]", base.replace("\"id\":\"main\"", "\"id\":\"../escape\""),
                base.replace("\"layers\"", "\"extra\":4,\"layers\""), "{x:1}", " ".repeat(65537))) {
            assertThrows(FxError.class, () -> FxDocument.read(bad));
        }
    }

    @Test public void compactExportMatchesTheOriginalSpecForEveryTemplate() {
        for (FxTemplate t : FxTemplate.values()) {
            for (String input : List.of("", t == FxTemplate.TRAIL ? "target=\"@e[name=\\\"My Star\\\",limit=1]\""
                    : t == FxTemplate.RIFT ? "accent=#44EF29 seed=-6"
                    : t.fields().get("material").choices().contains("rod") ? "material=rod size=.3"
                    : "material=glass accent=#44EF29")) {
                FxSpec s = FxSpec.of(t, input);
                FxDocument doc = new FxDocument(FxProject.single(s));
                String args = (doc.project().command() + " ").substring(("/particlevic play " + t.id() + " ").length());
                assertEquals(s, FxSpec.of(t, args));
                assertEquals(doc.project(), FxDocument.read(doc.canonical()).project());
            }
        }
    }
}
