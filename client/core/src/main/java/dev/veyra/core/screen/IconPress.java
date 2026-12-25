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
    private final Motion over = new Motion(120, false);

    IconPress(Icon icon, int side, Component name, Runnable action) {
        super(name, action);
        this.icon = icon;
        this.side = side;
    }

    @Override
    void draw(Canvas canvas) {
        over.go(isHovered());
        float hover = over.smooth();
        if (hover > 0) {
            canvas.round(left, top, wide, high, 7, Colors.mix(Colors.RAISED & 0xFFFFFF, Colors.RAISED, hover));
        }
        int size = canvas.px(side);
        canvas.icon(
                icon, left + (wide - size) / 2, top + (high - size) / 2, Colors.mix(Colors.MUTED, Colors.TEXT, hover));
    }
}
