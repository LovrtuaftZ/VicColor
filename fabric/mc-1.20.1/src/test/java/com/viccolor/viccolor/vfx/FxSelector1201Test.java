// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import static org.junit.Assert.*;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Entity selectors need Minecraft's registries. A standalone Forge JVM lacks its launch-time event bus. */
public class FxSelector1201Test {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @BeforeClass public static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static FxDocument doc(FxTemplate t, String values) {
        return new FxDocument(FxProject.single(FxSpec.of(t, values)));
    }

    @Test public void targetSyntaxIsValidatedBeforeOpeningAndBeforeSaving() throws Exception {
        var draft = new FxDraft(doc(FxTemplate.TRAIL, ""), null);
        assertFalse(draft.edit("target", "@a"));
        assertEquals("target", draft.error().code());
        draft.resetInvalid();
        assertThrows(FxError.class, () -> draft.load(doc(FxTemplate.TRAIL, "target=@a"), null));
        assertFalse(draft.canUndo());
        assertTrue(draft.edit("target", "@e[name=\"My Star\",limit=1]"));
        String command = draft.command("^ ^1.6 ^9");
        assertFalse(command.contains(" at "));
        assertEquals(draft.project(), FxDraft1201Test.resolve(command, new FxLibrary(temp.getRoot().toPath())));
    }
}
