// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

/** A frozen camera and a few uniform blocks, independent of subsequent timeline edits.
 * Fabric's picture-in-picture pass handles the texture lifetime, clipping and GUI scaling. */
final class FxFieldView extends PictureInPictureRenderer<FxFieldView.State> {
    private final FxFieldPass pass = new FxFieldPass();
    private final ProjectionMatrixBuffer camera = new ProjectionMatrixBuffer("VicColor / editor");
    private static boolean failed;
    private State last;

    record State(ScreenRectangle bounds, Matrix3x2f pose, Matrix4f projection,
                 FxFieldPass.Block[] layers) implements PictureInPictureRenderState {
        @Override public int x0() { return bounds.left(); }
        @Override public int y0() { return bounds.top(); }
        @Override public int x1() { return bounds.right(); }
        @Override public int y1() { return bounds.bottom(); }
        @Override public float scale() { return 1; }
        @Override public ScreenRectangle scissorArea() { return bounds; }
    }

    private FxFieldView(PictureInPictureRendererRegistry.Context ctx) {
        super(ctx.bufferSource());
        failed = false;
    }

    static void register() { PictureInPictureRendererRegistry.register(FxFieldView::new); }

    static boolean supported() {
        if (failed) return false;
        try { return FxFieldPass.studioAvailable(); }
        catch (RuntimeException unavailable) {
            failed = true;
            LogUtils.getLogger().warn("VicColor using sampled field previews", unavailable);
            return false;
        }
    }

    static Matrix4f projection(ScreenRectangle area, float focal, double dx, double dy) {
        float w = area.width(), h = area.height();
        return new Matrix4f().setPerspective((float) Math.toRadians(60), w/h, .025f, 131072)
                .m00(2*focal/w).m11(2*focal/h).m20((float) (-2*dx/w)).m21((float) (2*dy/h));
    }

    @Override protected boolean textureIsReadyToBlit(State state) { return state == last; }
    @Override public Class<State> getRenderStateClass() { return State.class; }
    @Override protected String getTextureLabel() { return "VicColor / field preview"; }

    @Override protected void renderToTexture(State state, PoseStack poses) {
        failed = !pass.studio(state.layers(), camera.getBuffer(state.projection()));
        last = failed ? null : state;
    }

    @Override public void close() {
        pass.clear();
        camera.close();
        super.close();
    }
}
