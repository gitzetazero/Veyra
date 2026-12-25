// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;

/** The hands leave their shape behind as they move. */
public final class HandEcho extends HandGlow {
    private final Level length = has(Level.percent("length"));

    public HandEcho() {
        super("hand_echo", Icon.ECHO);
        colors(1);
    }

    float length() {
        return 0.55F * length.part();
    }
}
