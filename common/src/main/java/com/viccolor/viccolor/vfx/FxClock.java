// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

/** Position is independent of the number of render calls. Bases may be server game ticks or local preview ticks. */
public final class FxClock {
    private double base;
    private double offset;
    private boolean paused;
    private boolean loop;
    private int duration;

    public FxClock(int duration, double now, double offset, boolean paused) {
        this.duration = duration;
        this.paused = paused;
        seek(now, offset);
    }

    public double at(double now) {
        double t = offset + (paused ? 0 : Math.max(0, now - base));
        if (loop && !paused) return t % duration;
        return Math.min(duration, t);
    }

    public void seek(double now, double target) {
        base = now;
        offset = Math.min(duration, Math.max(0, target));
    }

    public void pause(double now, boolean paused) {
        seek(now, at(now));
        this.paused = paused;
    }

    public void resize(double now, int duration) {
        double current = at(now);
        this.duration = duration;
        seek(now, current);
    }

    public void loop(double now, boolean loop) {
        seek(now, at(now));
        this.loop = loop;
    }

    public boolean paused() { return paused; }
    public boolean loop() { return loop; }
    public int duration() { return duration; }
}
