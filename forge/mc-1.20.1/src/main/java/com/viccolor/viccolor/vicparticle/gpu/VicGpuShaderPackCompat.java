package com.viccolor.viccolor.vicparticle.gpu;

import net.minecraftforge.fml.ModList;

/**
 * 检测 Iris/Oculus 光影是否启用。光影激活时 raw GL instancing 无法正确进入 Iris 合成管线，
 * 需回退原版 BufferBuilder + minecraft:particle 着色器（由 Iris 接管）。
 */
final class VicGpuShaderPackCompat {

    private static Boolean shaderPackInUse;
    private static long lastQueryMs;

    private VicGpuShaderPackCompat() {}

    static boolean isShaderPackInUse() {
        long now = System.currentTimeMillis();
        if (shaderPackInUse != null && now - lastQueryMs < 200L) {
            return shaderPackInUse;
        }
        lastQueryMs = now;
        shaderPackInUse = queryIrisShaderPackInUse();
        return shaderPackInUse;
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
        if (!ModList.get().isLoaded("oculus") && !ModList.get().isLoaded("iris")) {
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
