// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

/** How many pixels of the screen one unit of VEYRA's interface takes. */
public final class Scale {
    /** Only a few sizes, each with its own letters and shapes, so that everything is sharp. */
    static final float[] STEPS = {0.75F, 1, 1.5F, 2, 3, 4};

    /** Units that have to fit from top to bottom. */
    private static final int TALLEST = 616;

    private Scale() {}

    /** Follows the size that the player has chosen for the game's own interface, as long as it fits. */
    public static float of(int guiScale, int windowHeight) {
        float unit = STEPS[0];
        for (float step : STEPS) {
            if (step * 2 <= guiScale && step * TALLEST <= windowHeight) {
                unit = step;
            }
        }
        return unit;
    }
}
