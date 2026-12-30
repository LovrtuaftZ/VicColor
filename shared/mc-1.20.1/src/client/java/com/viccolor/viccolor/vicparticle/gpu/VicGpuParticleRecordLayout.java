// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;


/**
 * std430 {@code ParticleRecord} 布局，与 GLSL 结构体一致（11×16 字节 = 176）。
 *
 * <p>此前误用 128 字节会导致 {@code prevWorldPos}（字节偏移 128）读写越界崩溃。
 */
public final class VicGpuParticleRecordLayout {

    /** 单粒子 GPU 记录字节数（std430 对齐后）。 */
    public static final int RECORD_BYTES = 176;
    public static final int RECORD_FLOATS = RECORD_BYTES / 4;

    public static final int FLAG_ALIVE = 1;
    public static final int FLAG_EXPR = 2;

    // Params (float index = byte offset / 4)
    public static final int ORIGIN = 0;
    public static final int SPEED_SCALE = 3;
    /** 字面量：localOffset；表达式：startPos。 */
    public static final int LOCAL_OFFSET_OR_START = 4;
    public static final int PARTICLE_TYPE = 7;
    public static final int ORBIT_PIVOT = 8;
    public static final int ORBIT_PIVOT_PAD = 11;
    public static final int ORBIT_ROT_SPEED = 12;
    public static final int ORBIT_ROT_SPEED_PAD = 15;
    public static final int WHOLE_VEL = 16;
    public static final int SCALE_CONST = 19;
    public static final int COLOR_CONST = 20;
    public static final int BASE_QUAD_SIZE = 24;
    public static final int MAX_AGE = 25;
    public static final int LIFETIME = 26;
    public static final int FLAGS = 27;
    // State
    public static final int WORLD_POS = 28;
    public static final int AGE = 31;
    public static final int PREV_WORLD_POS = 32;
    public static final int QUAD_SIZE = 35;
    public static final int ORBIT_ROT = 36;
    public static final int ORBIT_ROT_PAD = 39;
    public static final int WHOLE_OFFSET = 40;
    public static final int PACKED_LIGHT = 43;

    public static int packFlags(boolean alive, boolean exprMode, int programId) {
        int flags = 0;
        if (alive) {
            flags |= FLAG_ALIVE;
        }
        if (exprMode) {
            flags |= FLAG_EXPR;
        }
        flags |= (programId & 0xFFFF) << 8;
        return flags;
    }

    public static int programIdFromFlags(int flags) {
        return (flags >> 8) & 0xFFFF;
    }

    private VicGpuParticleRecordLayout() {}
}
