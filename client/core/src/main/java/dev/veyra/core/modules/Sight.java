// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.option.Level;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Live;

/** How much is seen at once, and how wide it looks. */
public final class Sight extends Live {
    private final Level angle = has(new Level("angle", 90, 30, 140, 5, "°"));
    private final Toggle steady = has(new Toggle("steady", true));
    private final Level stretch = has(new Level("stretch", 0, 0, 60, 5, " %"));

    Sight() {
        super("sight", Icon.SIGHT, Category.CAMERA);
    }

    /** `usual` is what the game would show: it changes with speed, and under water. */
    public float angle(float usual, float chosen) {
        return !on() ? usual : steady.on() ? angle.value() : Math.min(160, usual * angle.value() / chosen);
    }

    /** The width that the picture is made for. The screen then makes it wider. */
    public float width(float usual) {
        return on() ? usual / (1 + stretch.part()) : usual;
    }
}
