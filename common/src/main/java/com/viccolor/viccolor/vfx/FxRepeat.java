// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

/** One bounded, non-overlapping clip. The final play ends without an extra gap. */
public record FxRepeat(int plays, int gap) {
    public static final FxRepeat ONCE = new FxRepeat(1, 0);
    public FxRepeat {
        if (plays < 1 || plays > 16) throw new FxError("plays", "range", "1", "16");
        if (gap < 0 || gap > FxTemplate.MAX_DURATION) throw new FxError("gap", "range", "0t", "7200t");
        if (plays == 1 && gap != 0) throw new FxError("gap", "condition", "plays>1");
    }
    public int span(int duration) { return plays * duration + (plays - 1) * gap; }
}
