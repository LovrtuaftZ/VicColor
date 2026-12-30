// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

/** 二级 Asset 样式定义。 */
public record VicParticleAssetSubStyleDef(
        VicParticleAssetCategory category,
        String id,
        VicParticleAssetKind kind,
        String successLangKey,
        VicParticleDedicatedParamDef[] dedicatedParams) {

    public String fullSuccessKey() {
        return successLangKey;
    }
}
