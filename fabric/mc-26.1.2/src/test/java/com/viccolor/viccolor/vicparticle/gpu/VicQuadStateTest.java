// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu;

import static org.junit.Assert.*;

import com.viccolor.viccolor.vicparticle.VicParticleTestSupport;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.junit.After;
import org.junit.Test;

public class VicQuadStateTest extends VicParticleTestSupport {
    @After
    public void reset() {
        VicGpuParticleExtractBridge.reset();
    }

    private static QuadParticleRenderState submit(ParticlesRenderState owner, int count) {
        var state = VicGpuParticleExtractBridge.acquireState();
        assertTrue(state.isEmpty());
        state.add(SingleQuadParticle.Layer.OPAQUE_ITEMS, 1, 2, 3, 0, 0, 0, 1, 1, 0, 1, 0, 1, -1, 0);
        VicGpuParticleExtractBridge.submit(owner, state, count);
        return state;
    }

    @Test
    public void reuseOnlyAfterTheOwnerClearsItsQuads() {
        var cameraA = new ParticlesRenderState();
        var cameraB = new ParticlesRenderState();
        var first = submit(cameraA, 1);
        var second = submit(cameraB, 1);
        assertNotSame(first, second);
        assertFalse(first.isEmpty());
        cameraB.reset();
        assertTrue(second.isEmpty());
        assertSame(second, submit(cameraB, 1));
        assertFalse(first.isEmpty());
        cameraA.reset();
        assertFalse(second.isEmpty());
        cameraB.reset();
    }

    @Test
    public void releaseOversizedAndOldWorldBuffers() {
        var owner = new ParticlesRenderState();
        var large = submit(owner, 65_537);
        owner.reset();
        var normal = submit(owner, 1);
        assertNotSame(large, normal);
        owner.reset();
        VicGpuParticleExtractBridge.reset();
        assertNotSame(normal, VicGpuParticleExtractBridge.acquireState());
    }
}
