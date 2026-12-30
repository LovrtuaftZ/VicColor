// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Four families × eight point masks, ribbon cross-sections and UV-mapped surface treatments. */
final class FxAtlas {
    static final ResourceLocation ID = java.util.Objects.requireNonNull(ResourceLocation.tryBuild("viccolor", "dynamic/vfx_atlas"));
    static final int SIZE = 128, COLUMNS = 8, ROWS = 6;
    static final int HALO = 32, TRAIL = 33, SOFT = 37, VEIL = 38, FABRIC = 40, SHEEN = 44;
    static final float DU = 1f/COLUMNS, DV = 1f/ROWS;
    static final float INSET_U = .5f / (SIZE * COLUMNS);
    static final float INSET_V = .5f / (SIZE * ROWS);

    private FxAtlas() {}
    static float u(int tile) { return tile % COLUMNS * DU + INSET_U; }
    static float v(int tile) { return tile / COLUMNS * DV + INSET_V; }

    static int texture(String key) {
        if (key == null) return 0;
        return switch (key) {
            case "star" -> 1;
            case "diamond" -> 2;
            case "flare" -> 3;
            case "corona" -> 4;
            case "hex" -> 5;
            case "petal" -> 6;
            case "spark" -> 7;
            default -> 0;
        };
    }

    static int material(String key) {
        return switch (key) {
            case "neon" -> 1;
            case "glass" -> 2;
            case "mist" -> 3;
            default -> 0;
        };
    }

    static void create(Minecraft client) {
        NativeImage image = new NativeImage(COLUMNS * SIZE, ROWS * SIZE, true);
        for (int tile = 0; tile <= SHEEN; tile++) {
            for (int j = 0; j < SIZE; j++) {
                for (int i = 0; i < SIZE; i++) {
                    double x = (i + .5) * 2 / SIZE - 1;
                    double y = (j + .5) * 2 / SIZE - 1;
                    double alpha = profile(tile, x, y);
                    int argb = 0xffffff | ((int) (255 * Math.min(1, Math.max(0, alpha)) + .5) << 24);
                    image.setPixelRGBA((tile % COLUMNS) * SIZE + i, (tile / COLUMNS) * SIZE + j, argb);
                }
            }
        }
        client.getTextureManager().register(ID, new DynamicTexture(image));
    }

    private static double peak(double x, double w) { return Math.exp(-x*x*w); }

    static double profile(int tile, double u, double v) {
        double x = Math.abs(u), y = Math.abs(v);
        double r2 = x*x + y*y;
        double core = Math.exp(-r2 * 14);
        double edge = Math.max(0, 1 - r2);
        if (tile >= HALO) {
            double lip = peak(y - .9, 180);
            double taper = Math.max(0, 1-y);
            return switch (tile) {
                case HALO -> edge * edge * (.62 * Math.exp(-r2 * 4) + .38 * Math.exp(-r2 * 25));
                case TRAIL -> Math.min(1, taper * 7) * (.59 + .41 * Math.exp(-y*y*7));
                case TRAIL+1 -> taper * (.32 + .92*peak(y, 19)) + .75*peak(y - .69, 96);
                case TRAIL+2 -> .23*taper + .93*peak(y - .77, 120);
                case TRAIL+3 -> .76*taper*taper;
                case SOFT -> taper * Math.exp(-y*y*4.5);
                case VEIL -> edge * edge * (1 + 1.6*r2);
                case FABRIC -> .26 + .46*taper + .18*lip + .13*peak(y - .57*x, 150);
                case FABRIC+1 -> .18 + .65*lip + .44*peak(y, 65) + .58*peak(y - .46 + u*.13, 660);
                case FABRIC+2 -> .10 + .72*lip + .11*peak(y, 36) + .5*peak(y-.7+.42*x, 475);
                case FABRIC+3 -> taper * (.62 + .17 * Math.sin(u*35 + v*5) + .11 * Math.sin(u*89 - v*3));
                case SHEEN -> .36 * taper*taper + .24 * lip;
                default -> 0;
            };
        }
        double radius = Math.sqrt(r2);
        double alpha = switch (tile % 8) {
            case 0 -> Math.min(1, Math.max(0, (1-radius)*3.4)) * (.64 + .46 * Math.exp(-r2 * 2));
            case 1 -> edge * (1.36 * core + Math.exp(-x*y * 49) * (.9 - .4 * x)
                    + .34 * Math.exp(-Math.abs(x-y) * 28 - r2 * 4));
            case 2 -> Math.min(1, Math.max(0, (1 - 1.5*x - y) * 18)) * (.65 + .6 * core);
            case 3 -> edge * (1.25 * core + .92 * Math.exp(-y * 24) + .56 * Math.exp(-x * 29 - 8*y*y));
            case 4 -> .91 * peak(radius - .69, 275) + .56 * peak(radius - .86, 1150) + .19 * core;
            case 5 -> .94 * peak(Math.max(x, .5*x + .866*y) - .69, 190) + .29 * core;
            case 6 -> Math.max(0, 1 - 2.6*peak(v+.3, .8)*Math.abs(u - .14*v*v) - Math.pow(y, 1.9)) * edge * 2.2;
            default -> edge * (.96*peak(x, 73) + .5*peak(x, 525) + .24*core);
        };
        return switch (tile / 8) {
            case 1 -> Math.min(1, alpha * alpha * 1.38) + .22*peak(alpha-.42, 95);
            case 2 -> .18*alpha + .82*peak(alpha-.54, 36) + .48*alpha*peak(u + v*.51 - .12, 100);
            case 3 -> edge * (.44*alpha + .45*peak(radius, 3.5) + .10*alpha*Math.cos(u*22 + v*11));
            default -> alpha;
        };
    }
}
