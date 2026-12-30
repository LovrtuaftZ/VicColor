// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

/** 模型本地坐标单轴：相对默认 pivot 的偏移，或绝对坐标。 */
public enum ModelLocalAxis {
  /** 使用该轴默认 pivot 分量（几何中心 / 原点，由组类型决定）。 */
  DEFAULT,
  /** 默认 pivot 分量 + 偏移量。 */
  OFFSET,
  /** 绝对模型坐标。 */
  ABSOLUTE
}
