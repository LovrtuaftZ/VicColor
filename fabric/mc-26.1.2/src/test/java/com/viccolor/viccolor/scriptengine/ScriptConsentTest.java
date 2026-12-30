// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import static com.viccolor.viccolor.scriptengine.ScriptConsent.Access.*;
import static org.junit.Assert.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ScriptConsentTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private Path file() { return temp.getRoot().toPath().resolve("decisions.properties"); }
    private ScriptConsent session() { return new ScriptConsent(this::file); }

    @Test public void rememberedDecisionBindsBothNameAndBytes() throws Exception {
        var local = session();
        assertEquals(ASK, local.check("demo", "print(1)"));
        var first = local.next();
        assertEquals(ASK, local.check("demo", "print(1)"));
        assertSame(first, local.next());
        assertTrue(local.answer(first, true, true));
        assertFalse(local.answer(first, true, true));
        var again = session();
        assertEquals(ALLOW, again.check("demo", "print(1)"));
        assertEquals(ASK, again.check("other", "print(1)"));
        assertEquals(ASK, again.check("demo", "print(2)"));
        String file = Files.readString(file());
        assertFalse(file.contains("demo"));
        assertFalse(file.contains("print"));
        assertFalse(file.contains(temp.getRoot().getAbsolutePath()));
    }

    @Test public void staleAndDisconnectedPromptsCannotAuthorizeChanges() {
        var gate = session();
        assertEquals(ASK, gate.check("demo", "A"));
        var stale = gate.next();
        assertEquals(ASK, gate.check("demo", "B"));
        assertFalse(gate.answer(stale, true, true));
        assertEquals(ASK, gate.check("demo", "B"));
        var late = gate.next();
        gate.close();
        assertFalse(gate.answer(late, true, true));
        assertEquals(DENY, gate.check("demo", "B"));
        assertEquals(ASK, session().check("demo", "B"));
    }

    @Test public void sessionChoiceIsNotPersistedAndRefusalCanBeReset() {
        for (boolean allow : new boolean[]{false, true}) {
            var gate = session();
            assertEquals(ASK, gate.check("test", "one"));
            assertTrue(gate.answer(gate.next(), allow, false));
            assertEquals(allow ? ALLOW : DENY, gate.check("test", "one"));
            assertFalse(Files.exists(file()));
        }
        var gate = session();
        assertEquals(ASK, gate.check("test", "one"));
        assertTrue(gate.answer(gate.next(), false, true));
        assertEquals(DENY, session().check("test", "one"));
        assertTrue(gate.forgetAll());
        assertEquals(ASK, session().check("test", "one"));
    }

    @Test public void reloadRemovesDeletedRequestsWithoutGrantingThem() {
        var gate = session();
        assertEquals(ASK, gate.check("gone", "old"));
        var prompt = gate.next();
        assertEquals(ASK, gate.check("other", "new"));
        assertEquals(java.util.List.of("gone"), gate.retain(java.util.Set.of("other")));
        assertFalse(gate.answer(prompt, true, true));
        assertEquals("other", gate.next().id());
    }

    @Test public void corruptOrReadOnlyStorageNeverGrantsAccess() throws Exception {
        Files.writeString(file(), "bad=" + (char)92 + "uZZZZ");
        assertEquals(ASK, session().check("demo", "source"));
        var gate = new ScriptConsent(() -> {throw new SecurityException();});
        assertEquals(ASK, gate.check("demo", "source"));
        assertFalse(gate.answer(gate.next(), false, true));
        assertEquals(DENY, gate.check("demo", "source"));
        assertFalse(gate.forgetAll());
    }
}
