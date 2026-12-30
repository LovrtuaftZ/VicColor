// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.StringReader;
import net.minecraft.world.phys.Vec3;

/** P8 可选参数：单独一个 {@code -} 表示使用默认值。 */
public final class VicParticleDashUtil {

    public static final String STRING_DASH = "-";
    public static final int INTEGER_DASH = Integer.MIN_VALUE;
    public static final Vec3 ORIGIN_DASH = new Vec3(Double.NaN, Double.NaN, Double.NaN);

    private VicParticleDashUtil() {}

    public static boolean tryConsumeDash(StringReader reader) {
        reader.skipWhitespace();
        if (!reader.canRead() || reader.peek() != '-') {
            return false;
        }
        int mark = reader.getCursor();
        reader.skip();
        if (!reader.canRead() || Character.isWhitespace(reader.peek())) {
            return true;
        }
        reader.setCursor(mark);
        return false;
    }

    public static boolean isStringDash(String value) {
        return STRING_DASH.equals(value);
    }

    public static boolean isIntegerDash(int value) {
        return value == INTEGER_DASH;
    }

    public static boolean isDoubleDash(double value) {
        return Double.isNaN(value);
    }

    public static boolean isOriginDash(Vec3 value) {
        return value != null
                && Double.isNaN(value.x)
                && Double.isNaN(value.y)
                && Double.isNaN(value.z);
    }
}
