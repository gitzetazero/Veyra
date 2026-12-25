// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;

/** Grass, sand and stone all look the same way, so that large floors are even. */
public final class Straight extends Module {
    private static final int[] GREEN = {0xFF6FA24A, 0xFF7CB254, 0xFF5F8F3F, 0xFF86BC5E};

    public Straight() {
        super("straight", Icon.STRAIGHT, Category.WORLD);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        int side = Math.round(height * 0.24F);
        int cell = side / 4;
        side = cell * 4;
        int left = x + (width - 6 * side) / 2;
        int top = y + (height - 3 * side) / 2;
        for (int i = 0; i < 18 * 16; i++) {
            int block = i / 16;
            int turn = on() ? 0 : block * 7 % 4;
            int a = i % 4;
            int b = i % 16 / 4;
            int across = turn == 0 ? a : turn == 1 ? 3 - b : turn == 2 ? 3 - a : b;
            int down = turn == 0 ? b : turn == 1 ? a : turn == 2 ? 3 - b : 3 - a;
            canvas.rect(
                    left + block % 6 * side + across * cell,
                    top + block / 6 * side + down * cell,
                    cell,
                    cell,
                    GREEN[(a * 5 + b * 3 + a * b) % 4]);
        }
    }
}
