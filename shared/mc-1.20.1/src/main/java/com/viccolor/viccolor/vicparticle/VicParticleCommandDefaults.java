// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import net.minecraft.resources.ResourceLocation;

/** {@code maxAge} 及之后各参数的缺省值（未在命令中写出时使用）。 */
public final class VicParticleCommandDefaults {

    /** P8 全局默认粒子。 */
    public static final ResourceLocation DEFAULT_PARTICLE_ID =
            new ResourceLocation("minecraft", "end_rod");

    /** P8 默认 origin：执行者位置 + (0, 1, 0)。 */
    public static final double DEFAULT_ORIGIN_OFFSET_Y = 1.0d;

    /** P8 默认粒子总显示时长（tick）；两路径动画均为 0 时使用。 */
    public static final int DEFAULT_LIFETIME = 60;

    /** {@code maxAge <= 0}：不覆盖原版 lifetime，且不按 VicColor 逻辑寿命移除。 */
    public static final int VANILLA_MAX_AGE = 0;

    public static final double SPEED_SCALE = 1d;
    public static final double SAMPLE_START = 0d;
    public static final double SAMPLE_END = 6.283185307179586d;
    public static final int SAMPLE_RATE = 64;
    public static final double WHOLE_SCALE = 1d;
    public static final double ZERO = 0d;

    public static final String FORMULA_DASH = "-";
    public static final String EXPR_SHAPE_X = "t_sample";
    public static final String EXPR_SHAPE_Y = "sin(t_sample)";
    public static final String EXPR_SHAPE_Z = "0";
    public static final String EXPR_CURRENT_X = "startX";
    public static final String EXPR_CURRENT_Y = "startY";
    public static final String EXPR_CURRENT_Z = "startZ";

    public static final String COLOR_DEFAULT = "default";

    /** 每个字体像素对应的世界单位长度（默认 1/16 格）。 */
    public static final double GLYPH_SCALE = 0.0625d;
    /** 原版 1 格边长对应的 MC 像素数；图像行列间距以此为单位。 */
    public static final int MC_PIXELS_PER_BLOCK = 16;
    public static final double MC_PIXEL = 1d / MC_PIXELS_PER_BLOCK;
    public static final int PIXEL_STEP = 1;
    public static final double CHAR_SPACING = 0d;
    public static final double LINE_SPACING = 1d;
    public static final String FONT_DEFAULT = "default";

    /** 模型点云整体缩放（对应 color_pointcloud_exporter 的 scale）。 */
    public static final double MODEL_SCALE = 1d;
    /** 加载后每 N 个点取 1 个（运行时抽稀，导出密度在 Blender 侧由 sampling_density 控制）。 */
    public static final int MODEL_POINT_STEP = 1;
    /** 单组最多加载点数，0 表示使用内置上限。 */
    public static final int MODEL_MAX_POINTS = 0;
    /** 整体粒子 RGB 明暗倍率（1 为原色，0 为黑，可大于 1 提亮）。 */
    public static final double BRIGHTNESS = 1d;
    /** 逐点显现动画时长（游戏刻），0 表示一次性全部显示。 */
    public static final int DRAW_DURATION = 0;
    /** 图像像素 alpha 下限（0–1），低于此值的像素不生成粒子。 */
    public static final double ALPHA_THRESHOLD = 0.1d;
    /** 图像行/列间距（MC 像素，1=相邻，16≈隔 1 格）。 */
    public static final int IMAGE_ROW_SPACING = 1;
    public static final int IMAGE_COL_SPACING = 1;

    /** 图像序列默认帧率（逻辑帧；客户端按 20 TPS 累积推进）。 */
    public static final double SEQUENCE_FPS = 24.0d;
    /** 图像序列是否循环（1=循环，0=播完移除）。 */
    public static final int SEQUENCE_LOOP = 1;
    /**
     * 序列面片默认宽度（方块）。{@code scale} 前缀为该宽度；高度按帧宽高比推算。
     * 1080p 建议 {@code scale} 取 16–32。
     */
    public static final double SEQUENCE_DEFAULT_WIDTH_BLOCKS = 16.0d;

    private static final String[] SINGLE_COLOR = {"-", "-", "-", "-"};
    private static final String[] SHAPE_COLOR = {"-", "-", "-", "-", "-", "-", "-", "-"};

    private VicParticleCommandDefaults() {}

    public static String[] singleColorBundle() {
        return SINGLE_COLOR.clone();
    }

    public static String[] shapeColorBundle() {
        return SHAPE_COLOR.clone();
    }
}
