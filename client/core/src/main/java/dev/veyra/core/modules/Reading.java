// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;

/** A value and, smaller, what it is. */
final class Reading {
    private static final int GAP = 4;

    private final Label value = new Label(Type.VALUE);
    private final Label detail = new Label(Type.DETAIL);

    void value(String text) {
        value.set(text);
    }

    void detail(String text) {
        detail.set(text);
    }

    int width(Canvas canvas) {
        return value.width(canvas.unit()) + canvas.px(GAP) + detail.width(canvas.unit());
    }

    void draw(Canvas canvas, int x, int middle) {
        canvas.text(value, x, middle, Colors.TEXT);
        // On the same line as the value, whose letters are taller.
        int lower = canvas.px(1.4F);
        canvas.text(detail, x + value.width(canvas.unit()) + canvas.px(GAP), middle + lower, Colors.KNOB);
    }
}
