// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;

/** Hits in a row that have landed without getting one back. */
final class Combo extends HudModule {
    private final Reading reading = new Reading();
    private int last = -1;

    Combo() {
        super("combo", Icon.COMBO, Category.COMBAT, new Place(false, true, 16, 54));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        int row = Modules.moving() && Fight.row() < 2 ? 4 : Fight.row();
        if (row != last) {
            last = row;
            reading.value(Integer.toString(row));
        }
        reading.detail(I18n.get("veyra.combo"));
    }

    @Override
    boolean shows() {
        return last > 1;
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        size(reading.width(canvas) + 2 * canvas.px(SIDE_SPACE), canvas.px(CHIP));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        chip(canvas);
        reading.draw(canvas, left + canvas.px(SIDE_SPACE), top + height() / 2);
    }
}
