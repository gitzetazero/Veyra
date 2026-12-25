// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

/** The kinds of text that VEYRA uses. The build makes a font for each of them in every scale. */
public enum Type {
    TITLE(600, 15),
    TEXT(400, 15),
    NOTE(400, 13),
    VALUE(600, 17),
    DETAIL(600, 13);

    private final int weight;
    private final int size;

    Type(int weight, int size) {
        this.weight = weight;
        this.size = size;
    }

    /** Height in pixels of the screen. */
    int pixels(float unit) {
        return Math.round(size * unit);
    }

    String font(float unit) {
        return "w" + weight + "_" + pixels(unit);
    }
}
