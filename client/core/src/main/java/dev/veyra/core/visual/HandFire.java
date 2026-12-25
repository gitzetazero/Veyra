// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;

/** Hands on fire, of any colour. */
public final class HandFire extends HandGlow {
    private final Level height = has(Level.percent("flames"));

    public HandFire() {
        super("hand_fire", Icon.FIRE);
        colors(4);
    }

    float length() {
        return 0.62F * height.part();
    }
}
