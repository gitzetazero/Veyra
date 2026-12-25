// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import org.joml.Vector3f;

/** A smooth ribbon of light through some places, always turned to be seen. */
final class Band {
    private static final int MOST = 64;

    private final float[] x = new float[MOST];
    private final float[] y = new float[MOST];
    private final float[] z = new float[MOST];
    private final float[] half = new float[MOST];
    private final int[] color = new int[MOST];
    private final Vector3f across = new Vector3f();
    private int count;

    /** The next place, as the camera sees it, and how wide the ribbon is there to each side. */
    void through(float px, float py, float pz, float wide, int light) {
        if (count < MOST) {
            x[count] = px;
            y[count] = py;
            z[count] = pz;
            half[count] = wide;
            color[count++] = light;
        }
    }

    /** Draws it and leaves it empty. */
    void draw(Glow glow) {
        float beforeX = 0;
        float beforeY = 0;
        float beforeZ = 0;
        for (int i = 0; i < count; i++) {
            int a = Math.max(0, i - 1);
            int b = Math.min(count - 1, i + 1);
            across.set(x[b] - x[a], y[b] - y[a], z[b] - z[a]).cross(x[i], y[i], z[i]);
            float length = across.length();
            if (length > 1.0E-5F) {
                across.mul(half[i] / length);
            }
            if (i > 0) {
                int k = i - 1;
                glow.corner(Glow.Shape.RIBBON, x[k] - beforeX, y[k] - beforeY, z[k] - beforeZ, 0, 0, 0, color[k]);
                glow.corner(Glow.Shape.RIBBON, x[i] - across.x, y[i] - across.y, z[i] - across.z, 1, 0, 0, color[i]);
                glow.corner(Glow.Shape.RIBBON, x[i] + across.x, y[i] + across.y, z[i] + across.z, 1, 1, 0, color[i]);
                glow.corner(Glow.Shape.RIBBON, x[k] + beforeX, y[k] + beforeY, z[k] + beforeZ, 0, 1, 0, color[k]);
            }
            beforeX = across.x;
            beforeY = across.y;
            beforeZ = across.z;
        }
        count = 0;
    }
}
