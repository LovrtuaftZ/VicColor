// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import java.math.BigDecimal;
import java.util.Map;

/** Studio-only inverse control. A burst's shell translates with gravity but grows at speed blocks/second. */
final class FxBurstReach {
    static final String KEY = "burst_reach";
    private static final FxParam SPEED = FxTemplate.BURST.fields().get("speed");

    private FxBurstReach() {}

    static FxParam field(String radius) {
        BigDecimal r = new BigDecimal(radius);
        return FxParam.real(KEY, r.add(new BigDecimal(SPEED.initial())).doubleValue(),
                r.add(BigDecimal.valueOf(SPEED.min())).doubleValue(),
                r.add(BigDecimal.valueOf(SPEED.max())).doubleValue(), "b");
    }

    static String value(FxSpec spec) {
        return new BigDecimal(spec.get("radius")).add(new BigDecimal(spec.get("speed")))
                .stripTrailingZeros().toPlainString();
    }

    static void resolve(Map<String, String> inputs) {
        if (!inputs.containsKey(KEY)) return;
        String r = FxTemplate.BURST.fields().get("radius").normalize(inputs.get("radius"));
        String target = field(r).normalize(inputs.get(KEY));
        inputs.put("speed", new BigDecimal(target).subtract(new BigDecimal(r)).stripTrailingZeros().toPlainString());
    }
}
