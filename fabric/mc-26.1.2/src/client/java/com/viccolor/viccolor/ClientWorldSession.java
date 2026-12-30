// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor;

/**
 * Owned by the render thread. A dimension change replaces the level but keeps the play session.
 * Minecraft.destroy() can signal shutdown before it detaches the last level.
 */
final class ClientWorldSession {
    private final Runnable onLevel;
    private final Runnable onLeave;
    private boolean active;
    private boolean stopping;

    ClientWorldSession(Runnable onLevel, Runnable onLeave) {
        this.onLevel = onLevel;
        this.onLeave = onLeave;
    }

    void changeLevel(boolean present) {
        if (stopping) return;
        if (present) {
            active = true;
            onLevel.run();
        } else {
            leave();
        }
    }

    void stop() {
        stopping = true;
        leave();
    }

    private void leave() {
        if (!active) return;
        active = false;
        onLeave.run();
    }
}
