// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import net.minecraft.core.particles.SimpleParticleType;

/** {@code /particlevic pointcloud} 与 {@code model} 共用的客户端生成参数。 */
public interface VicParticlePointDisplaySpawnMessage {

    SimpleParticleType particleType();

    double originX();

    double originY();

    double originZ();

    String dataFile();

    int maxAge();

    double speedScale();

    double modelScale();

    int pointStep();

    int maxPoints();

    int drawDuration();

    double brightness();

    String exprSpatialScale();

    String exprGlobalScale();

    VicParticleTransformSpec transformSpec();

    String exprWholeOffsetX();

    String exprWholeOffsetY();

    String exprWholeOffsetZ();

    String exprSelfRotX();

    String exprSelfRotY();

    String exprSelfRotZ();

    /** 图像模式：跳过 alpha 低于此值的像素；点云/模型忽略。 */
    default double alphaThreshold() {
        return VicParticleCommandDefaults.ALPHA_THRESHOLD;
    }

    /** 图像行间距（MC 像素）；点云/模型忽略。 */
    default int rowSpacing() {
        return VicParticleCommandDefaults.IMAGE_ROW_SPACING;
    }

    /** 图像列间距（MC 像素）；点云/模型忽略。 */
    default int colSpacing() {
        return VicParticleCommandDefaults.IMAGE_COL_SPACING;
    }
}
