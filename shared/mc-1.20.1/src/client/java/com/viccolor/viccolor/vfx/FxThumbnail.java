// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Small silhouettes made from an independent sample. They never advance the editor's live trail. */
final class FxThumbnail {
    static final int N = 12;
    private final short[] dots = new short[N];
    private final FxLayer source;

    FxThumbnail(FxLayer layer) {
        source = layer;
        FxPlan plan = new FxPlan(layer);
        double t = layer.spec().duration() * .46;
        if (layer.spec().template() == FxTemplate.FOUNTAIN)
            t = Math.max(layer.spec().birthTick(0), t);
        if (plan.path() != null) {
            // The rehearsal briefly stops between ticks 76 and 100. Sample the first turn.
            t = Math.min(35, layer.spec().life());
            plan.path().rehearse(t, layer.spec().life());
        }
        FxFrame f = plan.sample(layer.start() + t);
        double minX=Double.MAX_VALUE, minY=minX, maxX=-minX, maxY=-minX;
        for (int i=0; i<f.count(); i++) {
            double x = f.x[i] + .22*f.z[i], y = f.y[i] + .45*f.z[i];
            minX=Math.min(minX,x); maxX=Math.max(maxX,x);
            minY=Math.min(minY,y); maxY=Math.max(maxY,y);
        }
        double unit = (N-1) / Math.max(.001,Math.max(maxX-minX,maxY-minY));
        for (int i=0; i<f.count(); i++) {
            int x = index((f.x[i] + .22*f.z[i] - .5*(minX+maxX))*unit);
            int y = index((.5*(minY+maxY) - f.y[i] - .45*f.z[i])*unit);
            dots[y] |= (short) (1<<x);
        }
    }

    boolean matches(FxLayer l) {
        return l == source || l.spec().equals(source.spec()) && l.curves().equals(source.curves());
    }
    private static int index(double x) { return Mth.clamp((int)Math.round(x+.5*(N-1)),0,N-1); }
    int row(int y) { return dots[y]; }

    void draw(GuiGraphics g, int x, int y, int color) {
        for (int j=0; j<N; j++) {
            int bits = row(j);
            // Adjacent pixels share one rectangle even for a completely filled surface.
            while (bits != 0) {
                int start=Integer.numberOfTrailingZeros(bits);
                int end=start+Integer.numberOfTrailingZeros(~(bits>>start));
                g.fill(x+start,y+j,x+end,y+j+1,color);
                bits &= -1<<end;
            }
        }
    }
}
