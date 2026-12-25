// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Motion;
import net.minecraft.network.chat.Component;

/** A button with only a drawing. */
final class IconPress extends Press {
    private final Icon icon;
    private final int side;
    /** Over a picture it needs something dark behind it to be seen. */
    private final boolean dark;

    private final Motion over = new Motion(120, false);

    IconPress(Icon icon, int side, Component name, Runnable action) {
        this(icon, side, name, false, action);
    }

    IconPress(Icon icon, int side, Component name, boolean dark, Runnable action) {
        super(name, action);
        this.icon = icon;
        this.side = side;
        this.dark = dark;
    }

    @Override
    void draw(Canvas canvas) {
        over.go(isHovered());
        float hover = over.smooth();
        if (dark) {
            canvas.round(left, top, wide, high, 7, Colors.mix(0xB3141518, 0xE6303236, hover));
        } else if (hover > 0) {
            canvas.round(left, top, wide, high, 7, Colors.mix(Colors.RAISED & 0xFFFFFF, Colors.RAISED, hover));
        }
        int size = canvas.px(side);
        canvas.icon(
                icon,
                left + (wide - size) / 2,
                top + (high - size) / 2,
                Colors.mix(dark ? Colors.TEXT : Colors.MUTED, Colors.TEXT, hover));
    }
}
