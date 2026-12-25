// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import net.minecraft.util.Util;

/** Something that goes between off and on in a moment. It takes no work while it is still. */
public final class Motion {
    /** The launcher's spring, in pairs of time and place. */
    private static final float[] SPRING = {
        0, 0, 0.12F, 0.36F, 0.26F, 0.88F, 0.38F, 1.07F, 0.46F, 1.09F, 0.62F, 1.02F, 0.78F, 0.995F, 1, 1
    };

    private final int millis;
    private boolean on;
    private long since;

    public Motion(int millis, boolean on) {
        this.millis = millis;
        this.on = on;
    }

    public void go(boolean next) {
        if (next != on) {
            long left = millis - Math.min(millis, Util.getMillis() - since);
            on = next;
            since = Util.getMillis() - left;
        }
    }

    public boolean on() {
        return on;
    }

    /** From 0 to 1, fast at first. */
    public float smooth() {
        float left = 1 - time();
        float moved = 1 - left * left * left;
        return on ? moved : 1 - moved;
    }

    /** From 0 to 1, going a little too far before it stops. */
    public float spring() {
        float moved = spring(time());
        return on ? moved : 1 - moved;
    }

    /** Fast at first, for a time that may be out of 0 to 1. */
    public static float ease(float time) {
        float left = 1 - Math.clamp(time, 0, 1);
        return 1 - left * left * left;
    }

    static float spring(float time) {
        for (int i = 2; i < SPRING.length; i += 2) {
            if (time <= SPRING[i]) {
                float along = (time - SPRING[i - 2]) / (SPRING[i] - SPRING[i - 2]);
                return SPRING[i - 1] + (SPRING[i + 1] - SPRING[i - 1]) * along;
            }
        }
        return 1;
    }

    private float time() {
        return Math.min(1, (float) (Util.getMillis() - since) / millis);
    }
}
