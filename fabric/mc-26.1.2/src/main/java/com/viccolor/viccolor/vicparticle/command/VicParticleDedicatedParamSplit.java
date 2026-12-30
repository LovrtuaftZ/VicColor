// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.command;

import java.util.ArrayList;
import java.util.List;

/** 将专用参数拆为前缀内四段：{@code textContent}、{@code font}、{@code facing*}、后缀。 */
final class VicParticleDedicatedParamSplit {

    record Result(
            VicParticleDedicatedParamDef[] earlyText,
            VicParticleDedicatedParamDef[] earlyFont,
            VicParticleDedicatedParamDef[] earlyFacing,
            VicParticleDedicatedParamDef[] late) {}

    private VicParticleDedicatedParamSplit() {}

    static Result split(VicParticleDedicatedParamDef[] params) {
        List<VicParticleDedicatedParamDef> earlyText = new ArrayList<>();
        List<VicParticleDedicatedParamDef> earlyFont = new ArrayList<>();
        List<VicParticleDedicatedParamDef> earlyFacing = new ArrayList<>();
        List<VicParticleDedicatedParamDef> late = new ArrayList<>();
        for (VicParticleDedicatedParamDef param : params) {
            if (param.earlyTextInPrefix()) {
                earlyText.add(param);
            } else if (param.earlyFontInPrefix()) {
                earlyFont.add(param);
            } else if (param.earlyFacingInPrefix()) {
                earlyFacing.add(param);
            } else {
                late.add(param);
            }
        }
        return new Result(
                toArray(earlyText), toArray(earlyFont), toArray(earlyFacing), toArray(late));
    }

    static int countLeadingRequired(VicParticleDedicatedParamDef[] params) {
        int count = 0;
        for (VicParticleDedicatedParamDef param : params) {
            if (param.required()) {
                count++;
            } else {
                break;
            }
        }
        return count;
    }

    /** 全部必填专用参数是否已在前缀 {@code textContent}/{@code font}/{@code facing*} 段内。 */
    static boolean allRequiredInEarlyPrefix(VicParticleDedicatedParamDef[] params) {
        for (VicParticleDedicatedParamDef param : params) {
            if (param.required()
                    && !param.earlyTextInPrefix()
                    && !param.earlyFontInPrefix()
                    && !param.earlyFacingInPrefix()) {
                return false;
            }
        }
        return true;
    }

    private static VicParticleDedicatedParamDef[] toArray(List<VicParticleDedicatedParamDef> list) {
        return list.toArray(VicParticleDedicatedParamDef[]::new);
    }
}
