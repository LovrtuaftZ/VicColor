// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

/** Asset 编译目标：shape 组或 single 粒子。 */
public enum VicParticleAssetKind {
    SHAPE,
    SINGLE,
    /** HUD 文字（8 通道 shape 颜色前缀）。 */
    TEXT,
    /** 模型 / 点云（8 通道 shape 颜色前缀）。 */
    POINT_DISPLAY,
    /** 图像（8 通道 shape 颜色前缀）。 */
    IMAGE
}
