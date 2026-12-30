// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

/** Column-vector transform. Rotate about local Z, X, Y in order, then move the layer. */
public final class FxPose {
    private double xx, xy, xz, yx, yy, yz, zx, zy, zz, dx, dy, dz;

    FxPose() { reset(); }
    void reset() {
        xx = yy = zz = 1;
        xy = xz = yx = yz = zx = zy = dx = dy = dz = 0;
    }
    void set(double scale, double roll, double pitch, double yaw, double x, double y, double z) {
        double a = Math.toRadians(roll), b = Math.toRadians(pitch), c = Math.toRadians(yaw);
        double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
        double cc = Math.cos(c), sc = Math.sin(c);
        xx = scale * (cc * ca + sc * sb * sa);
        xy = scale * (-cc * sa + sc * sb * ca);
        xz = scale * sc * cb;
        yx = scale * cb * sa;
        yy = scale * cb * ca;
        yz = -scale * sb;
        zx = scale * (-sc * ca + cc * sb * sa);
        zy = scale * (sc * sa + cc * sb * ca);
        zz = scale * cc * cb;
        dx = x; dy = y; dz = z;
    }
    public double x(double x, double y, double z) { return xx*x + xy*y + xz*z + dx; }
    public double y(double x, double y, double z) { return yx*x + yy*y + yz*z + dy; }
    public double z(double x, double y, double z) { return zx*x + zy*y + zz*z + dz; }
    void transform(double[] x, double[] y, double[] z, int i) {
        double a = x[i], b = y[i], c = z[i];
        x[i] = x(a,b,c); y[i] = y(a,b,c); z[i] = z(a,b,c);
    }
}
