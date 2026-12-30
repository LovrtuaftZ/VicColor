// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.preset;

import static org.junit.Assert.*;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UTFDataFormatException;
import org.junit.Test;

public class CommandBlockStorageTest {
    @Test
    public void commandBlockStorageHasBothCharacterAndModifiedUtfLimits() throws IOException {
        assertTrue(VicColorPreset.fitsCommandBlock("s".repeat(32_500)));
        assertFalse(VicColorPreset.fitsCommandBlock("s".repeat(32_501)));
        assertFalse(VicColorPreset.fitsCommandBlock("say a\nsay b"));
        for (String unit : new String[]{"星", "\ud83c\udf1f", "a\0星", "é星"}) {
            int bytes = switch (unit) {
                case "星" -> 3;
                case "é星" -> 5;
                default -> 6;
            };
            for (int n : new int[]{65_535 / bytes, 65_535 / bytes + 1}) {
                String text = unit.repeat(n);
                boolean fits = true;
                try {
                    new DataOutputStream(OutputStream.nullOutputStream()).writeUTF(text);
                } catch (UTFDataFormatException tooLong) {
                    fits = false;
                }
                assertEquals(fits && text.length() <= 32_500, VicColorPreset.fitsCommandBlock(text));
            }
        }
    }
}
