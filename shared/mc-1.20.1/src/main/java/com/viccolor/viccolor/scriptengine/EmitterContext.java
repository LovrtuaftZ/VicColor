// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.graalvm.polyglot.HostAccess;

/**
 * 暴露给 Python 的发射器上下文。Python 只能通过 {@link #spawn} 创建粒子，不得访问 Minecraft 对象。
 */
public final class EmitterContext {

    @HostAccess.Export public double time;
    @HostAccess.Export public long tick;
    @HostAccess.Export public int emitter_age;
    @HostAccess.Export public int sim_hz;
    @HostAccess.Export public final Random random;

    private final double originX;
    private final double originY;
    private final double originZ;
    private final List<ParticleSpawnCommand> pendingSpawns = new ArrayList<>();

    public EmitterContext(
            double originX,
            double originY,
            double originZ,
            double time,
            long tick,
            int emitterAge,
            int simHz,
            long seed) {
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.time = time;
        this.tick = tick;
        this.emitter_age = emitterAge;
        this.sim_hz = simHz;
        this.random = new Random(seed);
    }

    @HostAccess.Export
    public void spawn(
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            Object color,
            double size,
            Object lifetime) {
        int packedColor = color instanceof Number number ? number.intValue() : 0xFFFFFF;
        int requested =
                lifetime instanceof Number number ? number.intValue() : 40;
        int ticks;
        if (requested <= 0) {
            ticks = Integer.MAX_VALUE;
        } else {
            ticks = ScriptSimSettings.scaledLifetimeSteps(Math.max(1, requested));
        }
        float[] rgb = ParticleSpawnCommand.unpackRgb(packedColor);
        pendingSpawns.add(
                new ParticleSpawnCommand(
                        x,
                        y,
                        z,
                        vx,
                        vy,
                        vz,
                        rgb[0],
                        rgb[1],
                        rgb[2],
                        1f,
                        (float) size,
                        ticks));
    }

    /** 预留：程序化噪声。 */
    @HostAccess.Export
    public double noise(double x, double y, double z) {
        return 0.0;
    }

    /** 预留：玩家世界坐标。 */
    @HostAccess.Export
    public double[] player_pos() {
        return new double[] {0.0, 0.0, 0.0};
    }

    /** 预留：实体世界坐标。 */
    @HostAccess.Export
    public double[] entity_pos(String uuid) {
        return new double[] {0.0, 0.0, 0.0};
    }

    /** 预留：世界时间。 */
    @HostAccess.Export
    public long world_time() {
        return 0L;
    }

    public double originX() {
        return originX;
    }

    public double originY() {
        return originY;
    }

    public double originZ() {
        return originZ;
    }

    public List<ParticleSpawnCommand> drainSpawns() {
        if (pendingSpawns.isEmpty()) {
            return List.of();
        }
        List<ParticleSpawnCommand> copy = List.copyOf(pendingSpawns);
        pendingSpawns.clear();
        return copy;
    }
}
