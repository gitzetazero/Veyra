// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import java.util.concurrent.ThreadLocalRandom;

/** Small lights that fly and go out. There is room for a few and the oldest ones leave it for the new ones. */
final class Sparks {
    private static final int MOST = 512;

    private final double[] x = new double[MOST];
    private final double[] y = new double[MOST];
    private final double[] z = new double[MOST];
    private final float[] vx = new float[MOST];
    private final float[] vy = new float[MOST];
    private final float[] vz = new float[MOST];
    private final float[] age = new float[MOST];
    private final float[] life = new float[MOST];
    private final float[] size = new float[MOST];
    private final int[] color = new int[MOST];
    private final Glow.Shape shape;
    private final float weight;
    private int next;
    private int busy;

    Sparks(Glow.Shape shape, float weight) {
        this.shape = shape;
        this.weight = weight;
    }

    /** How strong each new one is, between half and all of it. */
    static float some() {
        return ThreadLocalRandom.current().nextFloat(0.5F, 1);
    }

    static float around(float most) {
        return ThreadLocalRandom.current().nextFloat(-most, most);
    }

    void add(double px, double py, double pz, float dx, float dy, float dz, float seconds, float big, int light) {
        int i = next;
        next = (next + 1) % MOST;
        busy = Math.min(MOST, busy + 1);
        x[i] = px;
        y[i] = py;
        z[i] = pz;
        vx[i] = dx;
        vy[i] = dy;
        vz[i] = dz;
        age[i] = 0;
        life[i] = seconds;
        size[i] = big;
        color[i] = light;
    }

    void clear() {
        busy = 0;
        java.util.Arrays.fill(life, 0);
    }

    void draw(Glow glow, View view) {
        if (busy == 0) {
            return;
        }
        float step = view.step();
        float slower = (float) Math.exp(-2.6 * step);
        boolean any = false;
        for (int i = 0; i < MOST; i++) {
            if (age[i] >= life[i]) {
                continue;
            }
            any = true;
            age[i] += step;
            vx[i] *= slower;
            vy[i] = vy[i] * slower - weight * step;
            vz[i] *= slower;
            x[i] += vx[i] * step;
            y[i] += vy[i] * step;
            z[i] += vz[i] * step;
            float left = 1 - Math.min(1, age[i] / life[i]);
            float big = size[i] * (0.35F + 0.65F * left);
            if (shape == Glow.Shape.STREAK) {
                // As long as it is fast, with its head where it is.
                float tail = 0.075F;
                float hx = view.x(x[i]);
                float hy = view.y(y[i]);
                float hz = view.z(z[i]);
                int light = Glow.fade(color[i], left * 1.6F);
                view.streak(
                        glow,
                        shape,
                        hx - vx[i] * tail,
                        hy - vy[i] * tail,
                        hz - vz[i] * tail,
                        vx[i] * tail,
                        vy[i] * tail,
                        vz[i] * tail,
                        big,
                        0,
                        light,
                        light);
                continue;
            }
            view.facing(
                    glow, shape, view.x(x[i]), view.y(y[i]), view.z(z[i]), big, 0, Glow.fade(color[i], left * 1.6F));
        }
        if (!any) {
            busy = 0;
        }
    }
}
