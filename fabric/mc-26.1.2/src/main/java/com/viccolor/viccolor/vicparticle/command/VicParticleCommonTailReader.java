// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import com.mojang.brigadier.context.CommandContext;
import com.viccolor.viccolor.vicparticle.ModelLocalVec3;
import com.viccolor.viccolor.vicparticle.VicParticleCommandDefaults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.world.phys.Vec3;

/** P8 Asset 编译辅助（局部坐标换算、尺寸公式）。 */
public final class VicParticleCommonTailReader {

    private VicParticleCommonTailReader() {}

    public static Vec3 localOffset(ModelLocalVec3 local) {
        return new Vec3(local.resolveX(0d), local.resolveY(0d), local.resolveZ(0d));
    }

    public static Vec3 worldFromLocal(Vec3 origin, ModelLocalVec3 local) {
        Vec3 off = localOffset(local);
        return origin.add(off.x, off.y, off.z);
    }

    public static String scaleFormula(double scale) {
        if (Math.abs(scale - 1.0) < 1e-9) {
            return VicParticleCommandDefaults.FORMULA_DASH;
        }
        return Double.toString(scale);
    }
}
