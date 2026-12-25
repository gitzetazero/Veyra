// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import net.minecraft.network.chat.Component;

/** A button with words, and a small drawing if it has one. */
final class TextPress extends Press {
    private static final int GAP = 8;

    private final Icon icon;
    private final Label label;
    private final boolean main;
    private final Motion over = new Motion(120, false);

    TextPress(Icon icon, Component name, boolean main, Runnable action) {
        super(name, action);
        this.icon = icon;
        this.main = main;
        label = new Label(main ? Type.TITLE : Type.TEXT, name.getString());
    }

    int width(float unit) {
        return label.width(unit) + (icon == null ? 0 : Math.round((18 + GAP) * unit));
    }

    @Override
    void draw(Canvas canvas) {
        over.go(active && isHovered());
        float hover = over.smooth();
        int middle = top + high / 2;
        int x = left + (wide - width(canvas.unit())) / 2;
        int color = Colors.mix(Colors.MUTED, Colors.TEXT, hover);
        if (main) {
            canvas.round(left, top, wide, high, 7, Colors.mix(Colors.TEXT, 0xFFFFFFFF, hover));
            color = Colors.BACKGROUND;
        } else if (!active) {
            color = Colors.OFF;
        }
        if (icon != null) {
            canvas.icon(icon, x, middle - canvas.px(18) / 2, color);
            x += canvas.px(18 + GAP);
        }
        canvas.text(label, x, middle, color);
    }
}
