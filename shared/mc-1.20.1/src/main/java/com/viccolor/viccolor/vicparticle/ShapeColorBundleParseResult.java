// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** shape 末尾颜色包解析结果；{@code drawDuration==0} 表示不启用路径绘制动效。 */
public record ShapeColorBundleParseResult(String[] channels, int drawDuration) {}
