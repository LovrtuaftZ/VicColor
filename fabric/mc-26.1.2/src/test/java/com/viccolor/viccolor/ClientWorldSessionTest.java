// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ClientWorldSessionTest {
    private final List<String> events = new ArrayList<>();
    private final ClientWorldSession session = new ClientWorldSession(
            () -> events.add("reset level"), () -> events.add("release"));

    @Test public void menuAndFailedLoginOwnNoWorldResources() {
        session.changeLevel(false);
        session.stop();
        assertTrue(events.isEmpty());
    }

    @Test public void dimensionChangeKeepsTheSession() {
        session.changeLevel(true);
        session.changeLevel(true);
        assertEquals(List.of("reset level", "reset level"), events);
        session.changeLevel(false);
        assertEquals("release", events.getLast());
    }

    @Test public void normalQuitThenReconnectReleasesEachSessionExactlyOnce() {
        for (int i = 0; i < 2; i++) {
            session.changeLevel(true);
            session.changeLevel(false);
            session.changeLevel(false);
        }
        session.stop();
        assertEquals(List.of("reset level", "release", "reset level", "release"), events);
    }

    @Test public void closingWindowReleasesBeforeLaterDetachAndCannotReopen() {
        session.changeLevel(true);
        session.stop();
        assertEquals(List.of("reset level", "release"), events);
        session.changeLevel(false);
        session.changeLevel(true);
        session.stop();
        assertEquals(2, events.size());
    }
}
