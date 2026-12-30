// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.scriptengine;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

public class ScriptLifecycleTest {
    @SuppressWarnings("unchecked")
    @Test public void queuedWarmupAndReadyCallbacksCannotEscapeToAnotherWorld() throws Exception {
        var ctor = ScriptManager.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        var manager = ctor.newInstance();
        var stateField = ScriptManager.class.getDeclaredField("state");
        stateField.setAccessible(true);
        var state = (AtomicReference<ScriptEngineState>) stateField.get(manager);
        var ensure = ScriptManager.class.getDeclaredMethod("ensureWorker");
        ensure.setAccessible(true);
        ensure.invoke(manager);
        var workerField = ScriptManager.class.getDeclaredField("worker");
        workerField.setAccessible(true);
        var executor = (ExecutorService) workerField.get(manager);
        var gate = new CountDownLatch(1);
        var queued = new ArrayList<Runnable>();
        var fired = new AtomicInteger();
        manager.bindMainThreadScheduler(queued::add);
        executor.execute(() -> {
            try { gate.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        });
        try {
            state.set(ScriptEngineState.READY);
            manager.startWarmupAsync(fired::incrementAndGet);
            assertEquals(1, queued.size());
            manager.shutdown();
            manager.startWarmupAsync(fired::incrementAndGet);
            manager.shutdown();
            queued.getFirst().run();
            assertEquals(0, fired.get());
            assertEquals(ScriptEngineState.IDLE, manager.state());
        } finally { gate.countDown(); }
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        assertEquals(ScriptEngineState.IDLE, manager.state());
        assertEquals(0, manager.loadedCount());
        assertNull(workerField.get(manager));
        assertTrue(manager.unavailableReason().isEmpty());
    }
}
