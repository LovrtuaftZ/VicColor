// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

/** 共享渲染帧序号与双通道（Refresh / Billboard）去重。 */
public final class VicRenderFrameGuard {

    private static int frameSerial;
    private static int refreshRenderedSerial = -1;
    private static int billboardRenderedSerial = -1;

    private VicRenderFrameGuard() {}

    public static void beginFrame() {
        frameSerial++;
        VicGpuIrisRenderBridge.beginIrisInstancedFrame();
    }

    public static int frameSerial() {
        return frameSerial;
    }

    /** @return {@code true} 若本帧 Refresh 通道尚未绘制 */
    public static boolean tryBeginRefreshPass() {
        if (refreshRenderedSerial == frameSerial) {
            return false;
        }
        refreshRenderedSerial = frameSerial;
        return true;
    }

    /** @return {@code true} 若本帧 Billboard 通道尚未绘制 */
    public static boolean tryBeginBillboardPass() {
        if (billboardRenderedSerial == frameSerial) {
            return false;
        }
        billboardRenderedSerial = frameSerial;
        return true;
    }

    /** @return 本帧 Refresh 是否已在主路径绘制 */
    public static boolean wasRefreshRendered() {
        return refreshRenderedSerial == frameSerial;
    }

    /** @return 本帧 Billboard 是否已在主路径绘制 */
    public static boolean wasBillboardRendered() {
        return billboardRenderedSerial == frameSerial;
    }

    public static void reset() {
        VicGpuParticleExtractBridge.reset();
        frameSerial = 0;
        refreshRenderedSerial = -1;
        billboardRenderedSerial = -1;
        VicGpuParticleRenderer.resetFrameStats();
    }
}
