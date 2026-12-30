// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

/** Client-only, per view, applied after culling. A prefix of the deterministic field
 * keeps the same seeds when the limit changes. Server clocks and saved projects are untouched. */
final class FxFieldBudget {
    static final int MIN = 4096, FULL = FxServer.MAX_FIELDS + FxTemplate.MAX_FIELD;
    static int limit = Math.min(FULL, Math.max(MIN, Integer.getInteger("viccolor.field.limit", FULL)));

    private FxFieldBudget() {}

    static int parse(String option) {
        if ("full".equals(option)) return FULL;
        return Integer.parseInt(FxParam.integer("budget",FULL,MIN,FULL,"").normalize(option));
    }

    /** Reserve one point per nonempty layer. Apportion the rest by cumulative weight so
     * rounding never exceeds the cap and even the last layer in a large show remains visible. */
    static int constrain(FxFieldPass.Block[] blocks, int cap) {
        int total = 0;
        for (var b : blocks) total += b.visible;
        if (total <= cap) return total;
        if (cap < blocks.length) throw new IllegalArgumentException("Field budget too small");
        int remaining = cap - blocks.length;
        long weight = total - blocks.length, cumulative = 0;
        int allocated = 0;
        for (var b : blocks) {
            cumulative += b.visible - 1;
            int target = (int) (cumulative * remaining / weight);
            int count = 1 + target - allocated;
            allocated = target;
            double ratio = Math.min(16, (double)b.visible / count);
            b.intensity *= (float) Math.sqrt(ratio);
            b.size *= (float) Math.sqrt(Math.sqrt(ratio));
            b.visible = count;
        }
        return cap;
    }
}
