package com.viccolor.viccolor.vicparticle.command;

/** P8 Asset 大类（Batch 1 起逐步扩展）。 */
public enum VicParticleAssetCategory {
    EXPLOSION("explosion"),
    TRAIL("trail"),
    ORBIT("orbit"),
    PLANE("plane"),
    CURVE("curve"),
    EMITTER("emitter"),
    MODEL("model"),
    POINTCLOUD("pointcloud"),
    IMAGE("image"),
    HUD("hud"),
    LEGACY("legacy");

    private final String id;

    VicParticleAssetCategory(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }
}
