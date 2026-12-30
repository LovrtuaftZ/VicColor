// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.viccolor.viccolor.VicColorFabric;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

/**
 * 单播放器纹理槽：仅保留当前帧在 GPU（约 1080p×RGBA ≈ 8MB），切帧时原地上传。
 */
public final class VicParticleSequenceTextureCache {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicInteger NEXT_ID = new AtomicInteger();

    private final Identifier textureId;
    private DynamicTexture texture;
    private int width;
    private int height;
    private int uploadedFrame = -1;
    private boolean closed;

    public VicParticleSequenceTextureCache(String sequenceId) {
        String safe =
                sequenceId == null
                        ? "seq"
                        : sequenceId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-:]", "_");
        this.textureId =
                Identifier.fromNamespaceAndPath(
                        VicColorFabric.MOD_ID,
                        "dynamic/sequence/" + safe + "_" + NEXT_ID.incrementAndGet());
    }

    public Identifier textureId() {
        return textureId;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public boolean ensureFrame(VicParticleSequenceLoader.FrameSource frame, int frameIndex) {
        if (closed || frame == null || frameIndex == uploadedFrame) {
            return texture != null && !closed;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return false;
        }
        try (InputStream in = VicParticleSequenceLoader.openFrame(frame)) {
            if (in == null) {
                LOGGER.warn(
                        "VicColor sequence: cannot open frame {}",
                        VicParticleSequenceLoader.describe(frame));
                return false;
            }
            NativeImage image = NativeImage.read(in);
            if (image.getWidth() > VicParticleSequenceLoader.MAX_FRAME_WIDTH
                    || image.getHeight() > VicParticleSequenceLoader.MAX_FRAME_HEIGHT) {
                LOGGER.warn(
                        "VicColor sequence: frame {}x{} exceeds 1080p cap",
                        image.getWidth(),
                        image.getHeight());
                image.close();
                return false;
            }
            if (texture == null) {
                width = image.getWidth();
                height = image.getHeight();
                texture = new DynamicTexture(() -> textureId.toString(), image);
                mc.getTextureManager().register(textureId, texture);
            } else if (image.getWidth() != width || image.getHeight() != height) {
                LOGGER.warn(
                        "VicColor sequence: frame size changed {}x{} -> {}x{}, skipped",
                        width,
                        height,
                        image.getWidth(),
                        image.getHeight());
                image.close();
                return false;
            } else {
                // 整帧替换，避免 1080p 逐像素拷贝
                texture.setPixels(image);
                texture.upload();
            }
            uploadedFrame = frameIndex;
            return true;
        } catch (Exception ex) {
            LOGGER.warn(
                    "VicColor sequence: failed to upload frame {}",
                    VicParticleSequenceLoader.describe(frame),
                    ex);
            return false;
        }
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            mc.getTextureManager().release(textureId);
        }
        VicParticleSequenceRenderTypes.invalidate(textureId);
        texture = null;
    }
}
