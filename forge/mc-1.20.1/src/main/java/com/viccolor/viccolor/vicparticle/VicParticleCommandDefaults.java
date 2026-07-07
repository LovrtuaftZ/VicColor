package com.viccolor.viccolor.vicparticle;

/** {@code maxAge} 及之后各参数的缺省值（未在命令中写出时使用）。 */
public final class VicParticleCommandDefaults {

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
    public static final int PIXEL_STEP = 1;
    public static final double CHAR_SPACING = 0d;
    public static final double LINE_SPACING = 1d;
    public static final String FONT_DEFAULT = "default";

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
