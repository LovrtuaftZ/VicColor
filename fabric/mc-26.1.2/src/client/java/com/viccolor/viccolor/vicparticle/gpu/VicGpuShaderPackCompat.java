// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import net.fabricmc.loader.api.FabricLoader;

/** 检测 Iris/Oculus 光影是否启用；用于 instancing 混合状态与 PMB 回退。 */
final class VicGpuShaderPackCompat {

    private static Boolean shaderPackInUse;
    private static long lastQueryMs;

    private VicGpuShaderPackCompat() {}

    static boolean isShaderPackInUse() {
        long now = System.currentTimeMillis();
        if (shaderPackInUse != null && now - lastQueryMs < 200L) {
            return shaderPackInUse;
        }
        boolean previous = shaderPackInUse != null ? shaderPackInUse : false;
        lastQueryMs = now;
        boolean current = queryIrisShaderPackInUse();
        if (shaderPackInUse != null && previous != current) {
            onShaderPackStateChanged(current);
        }
        shaderPackInUse = current;
        if (!current) {
            complementaryPack = null;
        }
        return shaderPackInUse;
    }

    private static void onShaderPackStateChanged(boolean active) {
        VicGpuBufferStorage.invalidatePersistentBindings();
        VicGpuShaderClientSetup.onShaderPackToggled();
        VicGpuIrisRenderBridge.invalidateLog();
        complementaryPack = null;
    }

    static void invalidateCache() {
        shaderPackInUse = null;
        complementaryPack = null;
    }

    private static Boolean complementaryPack;

    static boolean isComplementaryShaderPack() {
        if (!isShaderPackInUse()) {
            return false;
        }
        if (complementaryPack != null) {
            return complementaryPack;
        }
        complementaryPack = queryComplementaryPack();
        return complementaryPack;
    }

    private static boolean queryComplementaryPack() {
        try {
            Class<?> irisApi = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = irisApi.getMethod("getInstance").invoke(null);
            Object name = irisApi.getMethod("getShaderPackName").invoke(instance);
            if (name instanceof String packName) {
                String lower = packName.toLowerCase();
                return lower.contains("complementary");
            }
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
        return false;
    }

    private static boolean queryIrisShaderPackInUse() {
        FabricLoader loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("oculus") && !loader.isModLoaded("iris")) {
            return false;
        }
        try {
            Class<?> irisApi = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = irisApi.getMethod("getInstance").invoke(null);
            return (boolean) irisApi.getMethod("isShaderPackInUse").invoke(instance);
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }
}
