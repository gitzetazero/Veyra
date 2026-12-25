// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Motion;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Chests and the inventory arrive instead of being there at once. They can be used from the first moment. */
public final class Windows extends Module {
    private final Choice way = has(new Choice("arrival", "grow", "rise", "drop"));
    private final Level time = has(new Level("millis", 220, 80, 500, 20, " ms"));
    private @Nullable Screen seen;
    private long since;

    Windows() {
        super("windows", Icon.WINDOWS, Category.SCREEN);
    }

    /** Moves what will be drawn. */
    public void move(GuiGraphicsExtractor graphics, Screen screen) {
        if (screen != seen) {
            seen = screen;
            since = Util.getMillis();
        }
        place(graphics, 0, 0, screen.width, screen.height, (Util.getMillis() - since) / (float) time.value());
    }

    private void place(GuiGraphicsExtractor graphics, float x, float y, float width, float height, float moment) {
        float left = 1 - Motion.ease(moment);
        if (left <= 0) {
            return;
        }
        if (way.index() == 0) {
            float size = 1 - 0.22F * left;
            graphics.pose().translate(x + width / 2, y + height / 2);
            graphics.pose().scale(size, size);
            graphics.pose().translate(-x - width / 2, -y - height / 2);
        } else {
            graphics.pose().translate(0, (way.index() == 1 ? 0.35F : -0.35F) * height * left);
        }
    }

    /** It is over: the next one starts again. */
    public void closed() {
        seen = null;
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        long lap = Util.getMillis() % 1600;
        canvas.graphics().pose().pushMatrix();
        place(canvas.graphics(), x, y, width, height, lap / (float) time.value());
        int wide = canvas.px(150);
        int high = canvas.px(100);
        int left = x + (width - wide) / 2;
        int top = y + (height - high) / 2;
        canvas.round(left, top, wide, high, 7, 0xFF33373D);
        int side = canvas.px(13);
        for (int i = 0; i < 9 * 4; i++) {
            canvas.round(
                    left + canvas.px(8) + i % 9 * canvas.px(15),
                    top + canvas.px(12) + i / 9 * canvas.px(15) + (i >= 27 ? canvas.px(12) : 0),
                    side,
                    side,
                    2,
                    i % 7 == 2 ? 0xFF7FC4A8 : 0xFF23262B);
        }
        canvas.graphics().pose().popMatrix();
    }
}
