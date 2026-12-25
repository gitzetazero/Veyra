// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;

/** A module that changes what is seen of the world: its picture in the menu is the game itself. */
public abstract class Live extends Module {
    protected Live(String id, Icon icon, Category category) {
        super(id, icon, category);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        boolean hands = category() == Category.HANDS;
        if (!Lens.show(
                canvas, x, y, width, height, hands ? 0.70F : 0.5F, hands ? 0.74F : 0.5F, hands ? 0.55F : 0.72F)) {
            super.preview(canvas, x, y, width, height);
        }
    }
}
