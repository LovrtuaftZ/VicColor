package com.viccolor.viccolor.vicparticle;

/** shape 末尾颜色包解析结果；{@code drawDuration==0} 表示不启用路径绘制动效。 */
public record ShapeColorBundleParseResult(String[] channels, int drawDuration) {}
