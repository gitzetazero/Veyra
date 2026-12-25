// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.option.Choice;
import dev.veyra.core.ui.Icon;

/** The edges of the hands shine, or all of them. */
public final class HandLight extends HandGlow {
    private final Choice style = has(new Choice("hand_light", "edge", "solid", "glass"));

    public HandLight() {
        super("hand_light", Icon.HAND_LIGHT);
        colors(2);
    }

    int style() {
        return style.index();
    }
}
