// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.util.LinkedHashMap;
import java.util.Map;

/** Starting values only. After selection every component remains independently editable. */
enum FxLook {
    PEARL("light","orb","alpha","#BCF8FF","#83BEFF","#D0FFFF",".72","1","0",.1),
    ELECTRIC("neon","spark","add","#58FFF6","#765BFF","#7CA8FF","1.8","1.2","1",.21),
    OPAL("glass","hex","alpha","#CCEDFFC7","#FFC7E3","#E09EFF","1.25","1.32","0",.32),
    INCENSE("mist","petal","alpha","#E6BCFF9A","#7DAFFFC0","#7F54EF","1.45","1.46",".32",.48),
    EMBER("neon","flare","add","#FFB941","#F33659","#FF8E57","1.48","1.25",".72",.24),
    LUNAR("glass","corona","add","#FFDDA4","#CB9AFF","#A560FF","1.06","1.32","0",.34);

    final String id;
    final int dot;
    private final Map<String,String> style;
    private final double size;
    FxLook(String material, String shape, String blend, String color, String accent, String halo,
           String glow, String spread, String pulse, double size) {
        this.id = name().toLowerCase(java.util.Locale.ROOT);
        this.dot = FxParam.argb(color) | 0xff000000;
        this.size = size;
        this.style = Map.of("material", material, "texture", shape, "blend", blend, "color", color,
                "accent", accent, "aura", halo, "glow", glow, "spread", spread, "pulse", pulse, "tail", accent);
    }

    void apply(FxDraft draft) {
        var changes = new LinkedHashMap<>(style);
        // A weave's beads are spaced along an authored path. A fixed preset size can
        // obliterate the outline of a small charm or make a landmark's beads vanish.
        if (draft.template() != FxTemplate.RIFT && draft.template() != FxTemplate.WEAVE)
            changes.put("size", FxParam.number(size));
        draft.applyStyle(changes);
    }
}
