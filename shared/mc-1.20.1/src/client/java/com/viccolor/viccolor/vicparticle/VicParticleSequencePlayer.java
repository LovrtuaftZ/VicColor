// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** 单个序列播放实例：固定原点面片 + 按 fps 切帧。 */
public final class VicParticleSequencePlayer {

    private static final Logger LOGGER = LogUtils.getLogger();

    private final VicParticleSequenceLoader.SequenceData data;
    private final VicParticleSequenceTextureCache textures;
    private final double originX;
    private final double originY;
    private final double originZ;
    private final double widthBlocks;
    private final double heightBlocks;
    private final double fps;
    private final boolean loop;
    private final int maxAge;

    private int age;
    private int frameIndex;
    private double frameCursor;
    private boolean dead;
    private boolean textureReady;

    public VicParticleSequencePlayer(
            VicParticleSequenceLoader.SequenceData data,
            double originX,
            double originY,
            double originZ,
            double widthBlocks,
            double fps,
            int loop,
            int maxAge) {
        this.data = data;
        this.textures = new VicParticleSequenceTextureCache(data.sequenceId());
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.widthBlocks = widthBlocks;
        double aspect =
                data.frameHeight() > 0 && data.frameWidth() > 0
                        ? (double) data.frameHeight() / (double) data.frameWidth()
                        : 9.0d / 16.0d;
        this.heightBlocks = widthBlocks * aspect;
        this.fps = fps > 0d ? fps : VicParticleCommandDefaults.SEQUENCE_FPS;
        this.loop = loop != 0;
        this.maxAge = Math.max(0, maxAge);
        this.textureReady = textures.ensureFrame(data.frames().get(0), 0);
        if (!textureReady) {
            LOGGER.warn("VicColor sequence: failed to upload first frame for '{}'", data.sequenceId());
            dead = true;
        }
    }

    public boolean isDead() {
        return dead;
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

    public double widthBlocks() {
        return widthBlocks;
    }

    public double heightBlocks() {
        return heightBlocks;
    }

    public VicParticleSequenceTextureCache textures() {
        return textures;
    }

    public String sequenceId() {
        return data.sequenceId();
    }

    /** @return true 若仍存活 */
    public boolean tick() {
        if (dead) {
            return false;
        }
        age++;
        if (maxAge > 0 && age >= maxAge) {
            dispose();
            return false;
        }

        frameCursor += fps / 20.0d;
        int advance = (int) frameCursor;
        if (advance <= 0) {
            return true;
        }
        frameCursor -= advance;
        int next = frameIndex + advance;
        if (next >= data.frameCount()) {
            if (!loop) {
                dispose();
                return false;
            }
            next = next % data.frameCount();
        }
        if (next != frameIndex) {
            frameIndex = next;
            textureReady = textures.ensureFrame(data.frames().get(frameIndex), frameIndex);
            if (!textureReady) {
                dispose();
                return false;
            }
        }
        return true;
    }

    public void dispose() {
        if (dead) {
            return;
        }
        dead = true;
        textures.close();
    }
}
