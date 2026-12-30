// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vfx;

/**
 * The bolt's spatial grid and seed stay fixed between refreshes. Cache each noise octave's
 * endpoints and interpolate in the original order, including on backwards seeks. Partly revealed
 * tips use a scratch slot because their position is different on each sample.
 */
final class FxBoltNoise {
    private static final int LEVELS = 5;
    private static final double[] WEIGHTS = new double[LEVELS];
    static {
        for (int n = 0; n < LEVELS; n++) WEIGHTS[n] = 2.1 / Math.sqrt(4 << n);
    }

    private final int seed;
    private final int[] epochs;
    private final double[] fields;

    FxBoltNoise(int seed, int slots) {
        this.seed = seed;
        epochs = new int[slots];
        fields = new double[(slots + 1) * 2 * LEVELS];
    }

    double sample(int slot, double x, int frame, double mix, int salt) {
        int start = (slot < 0 ? epochs.length : slot) * 2 * LEVELS;
        int epoch = slot < 0 ? 0 : epochs[slot];
        if (epoch != frame+1) {
            // Adjacent epochs share one exact endpoint. Keep both (not a rounded delta)
            // so forwards and backwards scrubbing use identical values.
            boolean forward = epoch != 0 && epoch == frame;
            boolean backward = epoch == frame+2;
            for (int n = 0; n < LEVELS; n++) {
                int frequency = 4 << n;
                double p = x * frequency;
                int i = (int) p, k = salt * 97 + frequency, j = start + 2*n;
                double s = forward ? fields[j+1] : spatial(i, frame, k, p-i);
                double e = backward ? fields[j] : spatial(i, frame+1, k, p-i);
                fields[j] = s;
                fields[j+1] = e;
            }
            if (slot >= 0) epochs[slot] = frame+1;
        }
        double sum = 0;
        for (int n = 0; n < LEVELS; n++) {
            int i = start + 2*n;
            double s = fields[i];
            sum += (s + (fields[i+1] - s) * mix) * WEIGHTS[n];
        }
        return sum;
    }

    private double spatial(int i, int frame, int k, double fraction) {
        double a = random(i, frame, k);
        return a + (random(i+1, frame, k) - a) * fraction;
    }

    double random(int i, int at, int salt) {
        int b = seed ^ i * 0x632be59b ^ at * 0x9e3779b9 ^ salt * 0x85157af5;
        b ^= b >>> 16; b *= 0x7feb352d; b ^= b >>> 15; b *= 0x846ca68b;
        return (b ^ b >>> 16) / 2147483648.0;
    }
}
