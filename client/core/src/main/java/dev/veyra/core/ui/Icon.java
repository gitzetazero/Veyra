// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import java.util.List;

/** VEYRA's own drawings. They are kept as lines and drawn once for the size of the screen. */
public enum Icon {
    FPS(22, "M4 18a9 9 0 1 1 16 0M12 14l4-5"),
    COORDS(
            22,
            "M12 21C12 21 19 14.8 19 9.5a7 7 0 0 0-14 0C5 14.8 12 21 12 21z" + "M10 9.5a2 2 0 0 1 4 0a2 2 0 0 1-4 0z"),
    PING(22, "M5 19v-3M10 19v-7M15 19V8M20 19V4"),
    KEYS(22, "M8.5 3.5h7v7h-7zM3 13.5h18v7H3zM9 13.5v7M15 13.5v7"),
    CLICKS(22, "M6 9a6 6 0 0 1 12 0v6a6 6 0 0 1-12 0zM12 3v6"),
    ARMOR(22, "M12 3l7.5 2.5V11c0 5-3.3 8.3-7.5 10-4.2-1.7-7.5-5-7.5-10V5.5z"),
    EFFECTS(22, "M9.5 3h5M10.5 3v6L5 18.5A1.7 1.7 0 0 0 6.5 21h11a1.7 1.7 0 0 0 1.5-2.5L13.5 9V3M7.5 15h9"),
    ZOOM(22, "M4 10.5a6.5 6.5 0 0 1 13 0a6.5 6.5 0 0 1-13 0zM20.500 20.500l-5-5M10.5 8v5M8 10.5h5"),
    MOVE(18, "M12 3v18M3 12h18M9 6l3-3 3 3M9 18l3 3 3-3M6 9l-3 3 3 3M18 9l3 3-3 3"),
    CLOSE(20, "M6 6l12 12M18 6L6 18"),
    CHECK(18, "M5 12.5l4.500 4.500L19 7.500"),
    FRIENDS(
            18,
            "M5.500 8a3.500 3.500 0 0 1 7 0a3.500 3.500 0 0 1-7 0zM2.500 20a6.500 6.500 0 0 1 13 0"
                    + "M16 4.700a3.500 3.500 0 0 1 0 6.600M18.500 14.500a6.500 6.500 0 0 1 3 5.500"),
    LANGUAGE(18, "M3 12a9 9 0 0 1 18 0a9 9 0 0 1-18 0zM3 12h18M12 3C8 7 8 17 12 21C16 17 16 7 12 3z"),
    ACCESS(
            18,
            "M10.500 4.500a1.500 1.500 0 0 1 3 0a1.500 1.500 0 0 1-3 0zM4 9l8 1 8-1M12 10v5M12 15l-3.500 6M12 15l3.500 6"),
    PLAYERS(18, "M8 8a4 4 0 0 1 8 0a4 4 0 0 1-8 0zM4.500 20.500a7.500 7.500 0 0 1 15 0"),
    BUG(
            18,
            "M8 10a4 4 0 0 1 8 0v5a4 4 0 0 1-8 0zM12 10v9M3.500 13h4.500M16 13h4.500M5 6l3.500 3M19 6l-3.500 3M5 20l3.500-3M19 20l-3.500-3"),
    NOTE(18, "M4 5h16v11H11l-4 4v-4H4zM8 9.500h8M8 12.500h5"),
    /** The two halves of the logo. */
    MARK_LEFT(20, "M2.5 6h8.6L20 27h-7.6z"),
    MARK_RIGHT(20, "M20.9 6h8.6L20 27l-4.15-9.8z");

    private static final float BOX = 24;
    private static final float MARK_BOX = 32;

    /** Side in units of the interface. */
    final int side;

    private final String path;

    Icon(int side, String path) {
        this.side = side;
        this.path = path;
    }

    Mask draw(float unit) {
        int size = Math.round(side * unit);
        List<List<float[]>> lines = Path.parse(path);
        if (this == MARK_LEFT || this == MARK_RIGHT) {
            return Mask.shapes(size, lines, size / MARK_BOX);
        }
        return Mask.lines(size, lines, this == CLOSE ? 1.6F : 2, size / BOX);
    }
}
