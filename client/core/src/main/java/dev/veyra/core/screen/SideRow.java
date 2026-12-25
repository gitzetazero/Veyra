// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;

/** A place of the menu, in the column at its left. */
final class SideRow extends Press {
    private final Icon icon;
    private final boolean inner;
    private final Label name;
    private final Label count = new Label(Type.NOTE);
    private final IntSupplier counted;
    private final BooleanSupplier here;
    private final Motion over = new Motion(120, false);
    private final Motion chosen = new Motion(220, false);

    /** `inner` rows are part of the one above. */
    SideRow(Icon icon, boolean inner, Component title, IntSupplier counted, BooleanSupplier here, Runnable action) {
        super(title, action);
        this.icon = icon;
        this.inner = inner;
        this.counted = counted;
        this.here = here;
        name = new Label(inner ? Type.NOTE : Type.TEXT, title.getString());
    }

    @Override
    void draw(Canvas canvas) {
        over.go(active && isHovered());
        chosen.go(here.getAsBoolean());
        float lit = Math.max(over.smooth(), chosen.smooth());
        int middle = top + high / 2;
        int color = active ? Colors.mix(Colors.MUTED, Colors.TEXT, lit) : Colors.OFF;
        int text = left + canvas.px(40);
        if (inner) {
            int dot = canvas.px(2) * 2;
            canvas.round(
                    left + canvas.px(19) - dot / 2,
                    middle - dot / 2,
                    dot,
                    dot,
                    2,
                    Colors.mix(Colors.OFF, Colors.TEXT, lit));
        } else {
            canvas.icon(icon, left + canvas.px(10), middle - canvas.px(18) / 2, color);
        }
        canvas.text(name, text, middle, color);
        int on = counted.getAsInt();
        if (on > 0) {
            count.set(Integer.toString(on));
            canvas.text(count, left + wide - canvas.px(12) - count.width(canvas.unit()), middle, Colors.FAINT);
        }
    }
}
