// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;

/** 循环命令方块重复下发相同公式时复用编译结果，避免 exp4j 重复构建。 */
public final class VicParticleFormulaCache {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ConcurrentHashMap<String, VicParticleCompiledFormula> MOTION = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, VicParticleCompiledFormula> COLOR = new ConcurrentHashMap<>();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private VicParticleFormulaCache() {}

    public static VicParticleCompiledFormula motion(String raw) {
        return MOTION.computeIfAbsent(normalize(raw), r -> compileMotion(r, "motion"));
    }

    public static VicParticleCompiledFormula color(String raw) {
        return COLOR.computeIfAbsent(normalize(raw), r -> compileColor(r, "color"));
    }

    private static VicParticleCompiledFormula compileMotion(String raw, String channel) {
        VicParticleCompiledFormula f = VicParticleCompiledFormula.compileMotion(raw);
        warnIfFallback(raw, f, 0d, channel);
        return f;
    }

    private static VicParticleCompiledFormula compileColor(String raw, String channel) {
        VicParticleCompiledFormula f = VicParticleCompiledFormula.compileColor(raw);
        warnIfFallback(raw, f, 1d, channel);
        return f;
    }

    private static void warnIfFallback(
            String raw, VicParticleCompiledFormula compiled, double defaultValue, String channel) {
        if (!compiled.compileFailed) {
            return;
        }
        String s = normalize(raw);
        if (WARNED.add(channel + ":" + s)) {
            LOGGER.warn("VicColor formula compile failed ({}), using default {}: {}", channel, defaultValue, s);
        }
    }

    public static void clear() {
        MOTION.clear();
        COLOR.clear();
        WARNED.clear();
    }

    private static String normalize(String raw) {
        return raw == null ? "" : raw.trim();
    }
}
