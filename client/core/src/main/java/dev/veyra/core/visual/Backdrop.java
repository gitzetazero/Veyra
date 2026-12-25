// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Picture;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Scene;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/** The player's own image behind the first screen. */
public final class Backdrop extends Module {
    private final Picture picture = has(new Picture("wall", "menu"));
    private final Level dark = has(new Level("dark", 25, 0, 80, 5, " %"));
    private final Toggle moves = has(new Toggle("moves", true));
    private final Wall wall = new Wall(picture, "menu");

    public Backdrop() {
        super("backdrop", Icon.IMAGE, Category.SCREEN);
    }

    /** Whether it was drawn. Without an image, VEYRA's own place is there. */
    public boolean draw(GuiGraphicsExtractor graphics, int width, int height) {
        Identifier id = on() ? wall.id() : null;
        if (id == null) {
            return false;
        }
        // It covers all of the screen without being stretched, with a little more to move.
        float more = moves.on() ? 1.05F : 1;
        put(graphics, id, 0, 0, width, height, more, Scene.look(), Scene.lookUp());
        int color = Math.round(dark.part() * 255) << 24 | 0x05080C;
        graphics.fill(0, 0, width, height, color);
        return true;
    }

    private void put(
            GuiGraphicsExtractor graphics,
            Identifier id,
            int x,
            int y,
            int width,
            int height,
            float more,
            float lookX,
            float lookY) {
        float scale = Math.max((float) width / wall.width(), (float) height / wall.height()) * more;
        int wide = Math.round(wall.width() * scale);
        int high = Math.round(wall.height() * scale);
        float freeX = wide - width;
        float freeY = high - height;
        float atX = freeX / 2 + (more > 1 ? lookX * freeX / 2 : 0);
        float atY = freeY / 2 + (more > 1 ? lookY * freeY / 2 : 0);
        graphics.blit(GuiPipeline.TEXTURED, id, x, y, atX, atY, width, height, wide, high);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        Identifier id = wall.id();
        if (id != null) {
            put(canvas.graphics(), id, x, y, width, height, 1, 0, 0);
            canvas.rect(x, y, width, height, Math.round(dark.part() * 255) << 24 | 0x05080C);
        }
        int side = canvas.px(64);
        for (int i = 0; i < 4; i++) {
            canvas.round(
                    x + width / 2 - side,
                    y + height / 2 - canvas.px(8) + i * canvas.px(17),
                    2 * side,
                    canvas.px(13),
                    4,
                    id == null ? 0x66434A54 : 0x99202428);
        }
    }
}
