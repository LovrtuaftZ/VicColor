// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Local perspective camera with independent zoom. The GUI consumes frozen vertex data,
 * never a reference to the mutable plan. World mode hands the same plan to FxRenderer.
 */
final class FxViewport {
    private final FxMesh mesh = new FxMesh();
    private final Matrix3f view = new Matrix3f();
    private final Batch[] batches = {new Batch(), new Batch(), new Batch()};
    private double distance = 10, centerY, zoom = 1, panX, panY;
    private float yaw, pitch;
    private double aspect = 1, uiScale = 1;
    private ScreenRectangle clip;
    private FxPreviewBounds autoBounds;
    private int submitted, active, visiblePoints;
    private FxFieldView.State fieldView;
    private boolean sampled;
    boolean sampled() { return sampled; }
    private FxScene cached;
    private int cachedMask, cachedLimit, actualField;
    private double guiScale;
    private double cachedTime;
    private ScreenRectangle cachedArea;

    int active() { return active; }
    int visiblePoints() { return visiblePoints; }
    double blocksPerPixel(ScreenRectangle area) {
        return distance / (1.19 * Math.min(area.width(), area.height()) * zoom);
    }
    private void invalidate() { cached = null; }

    int submitted() { return submitted; }
    int magnification() { return (int) Math.round(zoom * 100); }
    private record Framing(double extent, double center, double clearance) {}

    /** The exported command follows the latest parameters even when the author kept a close-up camera. */
    static String front(FxProject project) {
        double up, distance;
        var layers = project.layers();
        FxLibrary.Front front = FxLibrary.front(project);
        if (front != null) {
            up = front.up(); distance = front.distance();
        } else if (layers.size() > 1 || (!layers.isEmpty() && layers.get(0).spec().copies() > 1) || (!layers.isEmpty() && "xz".equals(layers.get(0).spec().get("plane")))) {
            var bounds = new FxPreviewBounds(project);
            up = bounds.worldHeight();
            distance = bounds.worldDistance(up);
        } else {
            Framing frame = framing(project);
            up = Math.max(frame.clearance, 1.6 - frame.center);
            double vertical = Math.abs(up + frame.center - 1.6);
            distance = Math.max(2, 2.1 * frame.extent + 1.5 * Math.max(0, vertical - frame.extent * .2));
        }
        return String.format(java.util.Locale.ROOT, "^ ^%.1f ^%.1f", up, distance);
    }

    void resize(ScreenRectangle area, ScreenRectangle clip, float uiScale) {
        if (!clip.equals(this.clip) || uiScale != this.uiScale) invalidate();
        this.clip = clip;
        this.uiScale = uiScale;
        aspect = (double) area.width() / Math.max(1, area.height());
        if (autoBounds != null) {
            distance = autoBounds.distance(aspect);
            invalidate();
        }
    }
    void zoom(double delta) { autoBounds = null; invalidate(); zoom = Mth.clamp(zoom * Math.pow(1.13, delta), .05, 25); }
    void pan(double x, double y) { autoBounds = null; invalidate(); panX += x; panY += y; }
    void rotate(double x, double y) {
        autoBounds = null;
        invalidate();
        yaw += (float) (x * .017);
        pitch = Mth.clamp(pitch + (float) (y * .017), -1.55f, 1.55f);
    }

    void fit(FxProject project) {
        invalidate();
        yaw = pitch = 0;
        panX = panY = 0;
        zoom = 1;
        autoBounds = null;
        if (project.layers().size() > 1 || project.layers().get(0).spec().copies() > 1) {
            autoBounds = new FxPreviewBounds(project);
            pitch = autoBounds.pitch;
            centerY = autoBounds.center();
            distance = autoBounds.distance(aspect);
            return;
        }
        if (project.layers().size() == 1) {
            FxSpec spec = project.layers().get(0).spec();
            if (spec.get("plane") != null) {
                if ("xz".equals(spec.get("plane"))) pitch = .68f;
                if ("yz".equals(spec.get("plane"))) yaw = 1.1f;
            }
        }
        Framing frame = framing(project);
        distance = Math.max(1.1, 3.05 * frame.extent);
        centerY = frame.center;
    }

    private static Framing framing(FxProject project) {
        double extent = .35, center = 0, clearance = .15;
        for (FxLayer layer : project.layers()) {
            FxSpec s = layer.spec();
            double radius = 0, y = 0;
            switch (s.template()) {
                case RING -> {
                    radius = s.number("radius") + s.number("size");
                    if (!"xz".equals(s.get("plane"))) clearance = Math.max(clearance, radius);
                }
                case BURST -> {
                    double t = s.life() * .031;
                    y = -.5 * s.number("gravity") * t * t;
                    radius = s.number("radius") + t * s.number("speed") + Math.abs(y) * .35 + s.number("size");
                    clearance = Math.max(clearance, radius - y);
                }
                case FOUNTAIN -> {
                    double speed = s.number("speed"), gravity = s.number("gravity"), t = s.life() * .05;
                    double top = gravity > 0 ? Math.min(t, speed / gravity) : t;
                    y = .45 * (speed * top - gravity * top * top * .5);
                    radius = Math.max(1.35 * y, t * speed * Math.sin(Math.toRadians(s.number("angle"))) * .83) + s.number("size");
                }
                case RIFT -> {
                    radius = Math.max(s.number("radius") * 1.22, s.number("depth") * .75);
                    clearance = Math.max(clearance, "xz".equals(s.get("plane")) ? s.number("depth") : radius);
                }
                case TRAIL -> radius = 2.55 + s.number("width");
                case BOLT -> {
                    radius = Math.max(.56 * s.number("reach"), Math.abs(s.number("bend")) + s.number("noise")*1.8);
                    clearance = Math.max(clearance, radius);
                }
                case SIGIL -> {
                    radius = s.number("radius") * 1.06 + .5 * s.number("size");
                    if (!"xz".equals(s.get("plane"))) clearance = Math.max(clearance, radius);
                }
                case SILK, WEAVE, FIELD -> {
                    radius = Math.max(s.number("radius") * 1.16, s.number("depth") * 1.14);
                    clearance = Math.max(clearance, "xz".equals(s.get("plane")) ? s.number("depth") : radius);
                }
            }
            if (!layer.curves().isEmpty()) {
                double offset = Math.max(bound(layer, "x", 0), Math.max(bound(layer, "y", 0), bound(layer, "z", 0)));
                double factor = bound(layer, "scale", 1);
                radius = Math.max(.35, radius * factor + offset);
                if (offset > 0 || factor > 1 || layer.curves().containsKey("pitch")
                        || layer.curves().containsKey("roll")) clearance = Math.max(clearance, radius);
            }
            if (radius > extent) { extent = radius; center = y; }
        }
        return new Framing(extent, center, clearance);
    }

    private static double bound(FxLayer layer, String channel, double fallback) {
        FxCurve curve = layer.curves().get(channel);
        if (curve == null) return fallback;
        double max = 0;
        for (var k : curve.keys()) max = Math.max(max, Math.abs(k.value()));
        return max;
    }

    void updateAnchor(FxScene scene, ScreenRectangle area, int screenWidth, int screenHeight) {
        var client = Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera();
        double d = distance / zoom;
        double pixel = 2 * Math.tan(Math.toRadians(client.options.fov().get()) * .5) * d / screenHeight;
        double dx = (area.left() + area.width() * .5 - screenWidth * .5 + panX) * pixel;
        double dy = (screenHeight * .5 - area.top() - area.height() * .5 - panY) * pixel;
        scene.anchor = camera.getPosition().add(new Vec3(camera.getLookVector()).scale(d))
                .subtract(new Vec3(camera.getLeftVector()).scale(dx))
                .add(new Vec3(camera.getUpVector()).scale(dy)).add(0, -centerY, 0);
    }

    FxTranslate beginMove(FxLayer layer, int time, ScreenRectangle area, double x, double y) {
        view.rotationX(pitch).rotateY(yaw);
        return new FxTranslate(layer, time, x, y, view, centerY, distance, distance / blocksPerPixel(area));
    }

    void draw(GuiGraphics graphics, ScreenRectangle area, FxScene scene, double time) {
        draw(graphics, area, scene, null, time);
    }

    void fitShow(double height, double range, float inclination) {
        invalidate();
        autoBounds = null;
        zoom = 1; panX = panY = 0;
        yaw = (float) Math.PI; pitch = inclination;
        centerY = height; distance = range;
    }

    void drawShow(GuiGraphics graphics, ScreenRectangle area, FxRehearsal show, double time) {
        draw(graphics, area, show.scenes[0], show, time);
    }

    private void draw(GuiGraphics graphics, ScreenRectangle area, FxScene scene, FxRehearsal show, double time) {
        view.rotationX(pitch).rotateY(yaw);
        float focal = 1.19f * Math.min(area.width(), area.height()) * (float) zoom;
        double scale = Minecraft.getInstance().getWindow().getGuiScale() * uiScale;
        float pixel = (float) (1.15 / (focal * scale));
        // Retain the frozen projection while scrubbing is idle. Rod UVs belong to a reloadable atlas.
        boolean hasField = show == null ? scene.project.fieldPoints() > 0 : show.fieldLayers > 0;
        boolean software = hasField && !FxFieldView.supported();
        boolean reuse = cachedLimit == FxFieldBudget.limit && software == sampled && cached == scene && time == cachedTime && cachedMask == scene.visibility()
                && guiScale == scale && area.equals(cachedArea) && !(show == null ? scene.hasRods : show.rods);
        if (reuse) {
            submit(graphics, clip);
            if (fieldView != null) FxFieldView.render(graphics, fieldView);
            return;
        }
        for (Batch batch : batches) batch.begin(area, (float) panX, (float) panY, focal);
        cached = scene; cachedArea = area; cachedTime = time; cachedMask = scene.visibility(); guiScale = scale;
        cachedLimit = FxFieldBudget.limit;
        submitted = active = visiblePoints = actualField = 0;
        sampled = software;
        fieldView = null;
        int count = 0;
        FxFieldPass.Block[] fields = hasField && !software ? new FxFieldPass.Block[show == null ? scene.layers.size() : show.fieldLayers] : null;
        if (show == null) {
            count = emit(scene, time, pixel, fields, 0, -view.m10 * centerY, -view.m11 * centerY, -distance - view.m12 * centerY);
        } else {
            for (FxScene cue : show.scenes) {
                double x = cue.anchor.x, y = cue.anchor.y - centerY, z = cue.anchor.z;
                count = emit(cue, time, pixel, fields, count,
                        view.m00*x + view.m10*y + view.m20*z,
                        view.m01*x + view.m11*y + view.m21*z,
                        view.m02*x + view.m12*y + view.m22*z - distance);
            }
        }
        submit(graphics, clip);
        if (count > 0) {
            Matrix4f projection = FxFieldView.projection(area, focal, panX, panY);
            var data = Arrays.copyOf(fields, count);
            actualField = FxFieldBudget.constrain(data, cachedLimit);
            visiblePoints += actualField;
            submitted += actualField;
            fieldView = new FxFieldView.State(clip, projection, data);
            FxFieldView.render(graphics, fieldView);
        }
    }

    private int emit(FxScene scene, double time, float pixel, FxFieldPass.Block[] fields, int count,
                     double ax, double ay, double az) {
        for (int i = 0; i < scene.layers.size(); i++) {
            if (!scene.shown(i)) continue;
            var layer = scene.layers.get(i);
            FxField field = layer.plan.field();
            if (field != null && fields != null) {
                if (!field.at(layer.plan.layer().localTime(time))) continue;
                FxFieldPass.Block block = fields[count++] = new FxFieldPass.Block();
                block.set(field, layer, ax, ay, az,
                        view, pixel, false);
                active++;
                continue;
            }
            FxFrame f = layer.sample(time);
            if (f.count() == 0) continue;
            active++;
            visiblePoints += f.count();
            var binding = layer.rod ? FxRenderer.rodSprite() : null;
            mesh.prepare(f, layer, ax, ay, az,
                    view, false, pixel, binding);
            submitted += mesh.emit(batches[layer.rod ? 0 : 1], false);
            submitted += mesh.emit(batches[2], true);
            mesh.release();
        }
        return count;
    }

    void guides(GuiGraphics g, ScreenRectangle area, FxScene scene, int selected, double time) {
        var font = Minecraft.getInstance().font;
        g.enableScissor(clip.left(), clip.top(), clip.right(), clip.bottom());
        try {
            selectedGuides(g, area, scene, selected, time);
            String counts = active+"/"+scene.layers.size()+"    "+visiblePoints+"/"+FxTemplate.MAX_POINTS;
            int field = scene.project.fieldPoints();
            if (field > 0) {
                String summary = sampled ? FxText.msg("ui.field", field, visiblePoints).getString()
                        : cachedLimit < field ? FxText.msg("ui.field_limit", actualField, field).getString()
                        : FxText.msg("ui.field_world", field).getString();
                counts = font.width(summary) + 16 < area.width() ? summary : FxText.msg("ui.field_world", field).getString();
            }
            int x = area.right()-font.width(counts)-9, y = area.bottom()-10;
            double unit = blocksPerPixel(area);
            int limit = Math.max(1, x-20);
            int pixels = Mth.clamp((int) Math.round(1/unit), 1, limit);
            String scale = 1/unit > limit || 1/unit < 1
                    ? FxParam.number(Math.round(pixels*unit*100)/100.0) + " b" : "1 b";
            // Keep labels legible across the split background, even over a bright surface.
            g.fill(6,y-15,14+Math.max(pixels,font.width(scale)),y+5,0xd40a1321);
            g.fill(x-4,y-7,area.right()-5,y+7,0xd40a1321);
            g.fill(10,y,10+pixels,y+1,FxWidgets.AQUA);
            g.fill(10,y-2,11,y+3,FxWidgets.AQUA);
            g.fill(10+pixels,y-2,11+pixels,y+3,FxWidgets.AQUA);
            g.drawString(font,scale,10,y-12,FxWidgets.TEXT,false);
            g.drawString(font,counts,x,y-4,FxWidgets.TEXT,false);
        } finally { g.disableScissor(); }
    }

    private void selectedGuides(GuiGraphics g, ScreenRectangle area, FxScene scene, int selected, double time) {
        double focal = distance / blocksPerPixel(area);
        int midX = area.left()+area.width()/2, midY = area.top()+area.height()/2;
        if (!scene.shown(selected)) return;
        motion(g, area, scene.project.layers().get(selected), time, focal);
        FxFrame f = scene.layers.get(selected).sample(time);
        if (f.count()==0) return;
        int x0=area.right(), y0=area.bottom(), x1=area.left(), y1=area.top();
        boolean trail = scene.layers.get(selected).plan.path() != null;
        for (int i=0; i<f.count(); i++) {
            double a=f.x[i], b=f.y[i]-centerY, c=f.z[i];
            double depth = distance-view.m02*a-view.m12*b-view.m22*c;
            if (depth < .025) continue;
            int x=(int)Math.round(midX+panX+(view.m00*a+view.m10*b+view.m20*c)*focal/depth);
            int sy=(int)Math.round(midY+panY-(view.m01*a+view.m11*b+view.m21*c)*focal/depth);
            x0=Math.min(x0,x); x1=Math.max(x1,x); y0=Math.min(y0,sy); y1=Math.max(y1,sy);
            if (trail && i%Math.max(1,f.count()/60)==0) g.fill(x,sy,x+1,sy+1,FxWidgets.ORANGE);
        }
        if (x1>=x0 && y1>=y0) g.renderOutline(x0-2,y0-2,x1-x0+5,y1-y0+5,0x8c57b9d5);
    }

    /** Project the selected layer's position path and the three axes' key times. */
    private void motion(GuiGraphics g, ScreenRectangle area, FxLayer l, double time, double focal) {
        FxCurve x = l.curves().get("x"), y = l.curves().get("y"), z = l.curves().get("z");
        if (x == null && y == null && z == null) return;
        double cx = area.left()+.5*area.width()+panX, cy = area.top()+.5*area.height()+panY;
        double at = l.localTime(time);
        int samples = Mth.clamp(l.spec().duration()*2, 32, 180);
        for (int i=0; i<=samples; i++) {
            mark(g, cx, cy, focal, x, y, z, (double) i / samples * l.spec().duration(), 0);
        }
        for (var c : l.curves().entrySet()) {
            if (c.getValue() == x || c.getValue() == y || c.getValue() == z) {
                for (var k : c.getValue().keys()) mark(g, cx, cy, focal, x, y, z, k.tick(), 1);
            }
        }
        if (at >= 0) mark(g, cx, cy, focal, x, y, z, at, 2);
    }

    private void mark(GuiGraphics g, double cx, double cy, double f,
                      FxCurve x, FxCurve y, FxCurve z, double t, int r) {
        double a = x == null ? 0 : x.at(t), b = (y == null ? 0 : y.at(t))-centerY, c = z == null ? 0 : z.at(t);
        double depth = distance-view.m02*a-view.m12*b-view.m22*c;
        if (depth < .025) return;
        int sx=(int)Math.round(cx+(view.m00*a+view.m10*b+view.m20*c)*f/depth);
        int sy=(int)Math.round(cy-(view.m01*a+view.m11*b+view.m21*c)*f/depth);
        if (r>0) g.renderOutline(sx-r-1,sy-r-1,2*r+3,2*r+3,FxWidgets.BASE);
        g.fill(sx-r,sy-r,sx+r+1,sy+r+1,r==2 ? FxWidgets.ORANGE : FxWidgets.AQUA);
    }

    /** 1.20.1 draws immediately. Reuse the projected arrays until the camera, playhead or masks change. */
    private void submit(GuiGraphics graphics, ScreenRectangle area) {
        if (batches[0].count == 0 && batches[1].count == 0 && batches[2].count == 0) return;
        graphics.flush();
        graphics.enableScissor(area.left(), area.top(), area.right(), area.bottom());
        var shader = RenderSystem.getShader();
        int texture = RenderSystem.getShaderTexture(0);
        try {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            Matrix4f pose = graphics.pose().last().pose();
            batches[0].draw(pose, TextureAtlas.LOCATION_PARTICLES);
            batches[1].draw(pose, FxAtlas.ID);
            if (batches[2].count != 0) {
                RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                        GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
                batches[2].draw(pose, FxAtlas.ID);
            }
        } finally {
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShader(() -> shader);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            graphics.disableScissor();
        }
    }

    private static final class Batch implements FxMesh.Sink {
        private float cx, cy, focal;
        private float[] xyuv = new float[4096];
        private int[] colors = new int[1024];
        private int count;

        void begin(ScreenRectangle area, float dx, float dy, float focal) {
            count = 0;
            this.focal = focal;
            cx = area.left() + .5f * area.width() + dx;
            cy = area.top() + .5f * area.height() + dy;
        }

        @Override
        public void vertex(float x, float y, float z, float u, float v, int color) {
            if (count == colors.length) {
                xyuv = Arrays.copyOf(xyuv, xyuv.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            float k = focal / Math.max(.025f, -z);
            int i = 4 * count;
            xyuv[i] = cx + x * k;
            xyuv[i + 1] = cy - y * k;
            xyuv[i + 2] = u;
            xyuv[i + 3] = v;
            colors[count++] = color;
        }

        void draw(Matrix4f pose, ResourceLocation atlas) {
            if (count == 0) return;
            RenderSystem.setShaderTexture(0, atlas);
            var tesselator = Tesselator.getInstance();
            var out = tesselator.getBuilder();
            out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int j = 0, i = 0; j < count; j++, i += 4) {
                out.vertex(pose, xyuv[i], xyuv[i + 1], 0)
                        .uv(xyuv[i+2], xyuv[i+3]).color(colors[j]).endVertex();
            }
            tesselator.end();
        }
    }
}
