// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Picture;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

/** The player's own image on every map, for the walls of their house. */
public final class Frames extends Module {
    private final Picture picture = has(new Picture("map_picture", "map"));
    private final Wall wall = new Wall(picture, "map");

    public Frames() {
        super("frames", Icon.FRAMES, Category.WORLD);
    }

    public Identifier map(Identifier usual) {
        Identifier own = on() ? wall.id() : null;
        return own == null ? usual : own;
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        int side = Math.round(height * 0.72F);
        int left = x + (width - side) / 2;
        int top = y + (height - side) / 2;
        int edge = canvas.px(7);
        canvas.rect(left - edge, top - edge, side + 2 * edge, side + 2 * edge, 0xFF8A6239, 0xFF6B4A2B);
        canvas.rect(left, top, side, side, 0xFFD6BE96);
        Identifier id = wall.id();
        if (id != null) {
            canvas.graphics().blit(GuiPipeline.TEXTURED, id, left, top, 0, 0, side, side, side, side);
        }
    }
}
