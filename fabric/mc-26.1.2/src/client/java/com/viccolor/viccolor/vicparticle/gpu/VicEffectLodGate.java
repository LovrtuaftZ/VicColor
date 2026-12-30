// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;



import com.mojang.blaze3d.systems.RenderSystem;

import com.viccolor.viccolor.scriptengine.ScriptEmitter;

import com.viccolor.viccolor.scriptengine.ScriptEmitterManager;

import java.util.HashMap;

import java.util.Map;

import net.minecraft.client.Camera;

import net.minecraft.client.Minecraft;

import org.joml.Vector3f;



/** P5-3：按相机距离（D₁/D₂）与可选发射器背对相机决定 draw/sim。 */

public final class VicEffectLodGate {



    private static int cachedFrameSerial = -1;

    private static final Map<Long, VicEffectLodTier> SIM_EMITTER_TIERS = new HashMap<>();

    private static final Map<Long, VicEffectLodTier> DRAW_EMITTER_TIERS = new HashMap<>();



    private static int lastSimOnlyEmitters;

    private static int lastFrozenEmitters;



    private VicEffectLodGate() {}



    /** 渲染帧初（WorldRenderEvents.START）：仅距离分档，供 Script sim 使用。 */

    public static void beginFrameSim(int frameSerial, Camera camera) {

        if (!VicGpuComputeConfig.enableEffectLod()) {

            cachedFrameSerial = frameSerial;

            SIM_EMITTER_TIERS.clear();

            DRAW_EMITTER_TIERS.clear();

            lastSimOnlyEmitters = 0;

            lastFrozenEmitters = 0;

            return;

        }



        if (frameSerial != cachedFrameSerial) {

            cachedFrameSerial = frameSerial;

            DRAW_EMITTER_TIERS.clear();

            lastSimOnlyEmitters = 0;

            lastFrozenEmitters = 0;

            rebuildEmitterTiers(

                    camera,

                    VicGpuComputeConfig.effectLodBoundsRadius(),

                    false,

                    SIM_EMITTER_TIERS);

        }

    }



    /**

     * 绘制前（Refresh / Billboard）：距离 + 可选背对相机；不读 RenderSystem 矩阵。

     *

     * <p>post-world 合成 pass 下 GL 投影/模型视图与粒子 draw 不一致，矩阵视锥会误杀半侧可见特效。

     */

    public static void beginFrameDraw(Camera camera) {

        if (!VicGpuComputeConfig.enableEffectLod()) {

            return;

        }

        if (!RenderSystem.isOnRenderThread()) {

            return;

        }



        lastSimOnlyEmitters = 0;

        lastFrozenEmitters = 0;

        rebuildEmitterTiers(

                camera,

                VicGpuComputeConfig.effectLodBoundsRadius(),

                VicGpuComputeConfig.enableEmitterFrustumCull(),

                DRAW_EMITTER_TIERS);

    }



    private static void rebuildEmitterTiers(

            Camera camera,

            float bounds,

            boolean applyBackfaceCull,

            Map<Long, VicEffectLodTier> out) {

        out.clear();

        for (ScriptEmitter emitter : ScriptEmitterManager.getInstance().view()) {

            VicEffectLodTier tier =

                    resolveTier(

                            camera,

                            emitter.originX(),

                            emitter.originY(),

                            emitter.originZ(),

                            bounds,

                            applyBackfaceCull);

            out.put(emitter.emitterId(), tier);

            if (tier == VicEffectLodTier.SIM_ONLY) {

                lastSimOnlyEmitters++;

            } else if (tier == VicEffectLodTier.FROZEN) {

                lastFrozenEmitters++;

            }

        }

    }



    public static VicEffectLodTier tierForEmitter(long emitterId) {

        if (!VicGpuComputeConfig.enableEffectLod()) {

            return VicEffectLodTier.ACTIVE;

        }

        VicEffectLodTier drawTier = DRAW_EMITTER_TIERS.get(emitterId);

        if (drawTier != null) {

            return drawTier;

        }

        VicEffectLodTier simTier = SIM_EMITTER_TIERS.get(emitterId);

        return simTier != null ? simTier : VicEffectLodTier.ACTIVE;

    }



    public static VicEffectLodTier simTierForEmitter(long emitterId) {

        if (!VicGpuComputeConfig.enableEffectLod()) {

            return VicEffectLodTier.ACTIVE;

        }

        VicEffectLodTier tier = SIM_EMITTER_TIERS.get(emitterId);

        return tier != null ? tier : VicEffectLodTier.ACTIVE;

    }



    public static VicEffectLodTier tierAt(double worldX, double worldY, double worldZ, float boundsRadius) {

        if (!VicGpuComputeConfig.enableEffectLod()) {

            return VicEffectLodTier.ACTIVE;

        }

        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null || mc.gameRenderer == null) {

            return VicEffectLodTier.ACTIVE;

        }

        Camera camera = mc.gameRenderer.getMainCamera();

        return resolveTier(camera, worldX, worldY, worldZ, boundsRadius, false);

    }



    public static boolean shouldDraw(double worldX, double worldY, double worldZ, float boundsRadius) {

        return tierAt(worldX, worldY, worldZ, boundsRadius) == VicEffectLodTier.ACTIVE;

    }



    public static boolean shouldSimulate(double worldX, double worldY, double worldZ, float boundsRadius) {

        VicEffectLodTier tier = tierAt(worldX, worldY, worldZ, boundsRadius);

        return tier != VicEffectLodTier.FROZEN;

    }



    public static boolean shouldDrawEmitter(long emitterId) {

        if (!VicGpuComputeConfig.enableEffectLod()) {

            return true;

        }

        VicEffectLodTier tier = DRAW_EMITTER_TIERS.get(emitterId);

        if (tier == null) {

            tier = SIM_EMITTER_TIERS.get(emitterId);

        }

        return tier == null || tier == VicEffectLodTier.ACTIVE;

    }



    public static boolean shouldSimulateEmitter(long emitterId) {

        if (!VicGpuComputeConfig.enableEffectLod()) {

            return true;

        }

        VicEffectLodTier tier = simTierForEmitter(emitterId);

        return tier != VicEffectLodTier.FROZEN;

    }



    public static int lastSimOnlyEmitterCount() {

        return lastSimOnlyEmitters;

    }



    public static int lastFrozenEmitterCount() {

        return lastFrozenEmitters;

    }



    public static void reset() {

        cachedFrameSerial = -1;

        SIM_EMITTER_TIERS.clear();

        DRAW_EMITTER_TIERS.clear();

        lastSimOnlyEmitters = 0;

        lastFrozenEmitters = 0;

    }



    private static VicEffectLodTier resolveTier(

            Camera camera,

            double worldX,

            double worldY,

            double worldZ,

            float boundsRadius,

            boolean applyBackfaceCull) {

        double camX = VicGpuGlCompat.camX(camera);

        double camY = VicGpuGlCompat.camY(camera);

        double camZ = VicGpuGlCompat.camZ(camera);

        double dx = worldX - camX;

        double dy = worldY - camY;

        double dz = worldZ - camZ;

        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        double adjusted = Math.max(0.0, dist - Math.max(0.0f, boundsRadius));



        double drawDist = VicGpuComputeConfig.effectLodDrawDistance();

        double simDist = VicGpuComputeConfig.effectLodSimDistance();

        if (adjusted > simDist) {

            return VicEffectLodTier.FROZEN;

        }

        if (adjusted > drawDist) {

            return VicEffectLodTier.SIM_ONLY;

        }

        if (applyBackfaceCull && dist > boundsRadius && isBehindCamera(camera, dx, dy, dz, dist, boundsRadius)) {

            return VicEffectLodTier.SIM_ONLY;

        }

        return VicEffectLodTier.ACTIVE;

    }



    /** 发射器 AABB 球心是否在相机后方（look·dir &lt; 0，带半径余量）。 */

    private static boolean isBehindCamera(

            Camera camera, double dx, double dy, double dz, double dist, float boundsRadius) {

        if (dist < 1e-4) {

            return false;

        }

        Vector3f look = new Vector3f(camera.forwardVector());

        double dot = (dx * look.x + dy * look.y + dz * look.z) / dist;

        float r = Math.max(boundsRadius, 0.5f);

        double sinHalf = Math.min(1.0, r / Math.max(dist, r));

        double cosMargin = Math.sqrt(Math.max(0.0, 1.0 - sinHalf * sinHalf));

        return dot < -cosMargin;

    }

}


