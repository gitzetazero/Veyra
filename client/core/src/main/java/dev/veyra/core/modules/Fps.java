// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

final class Fps extends HudModule {
    private final Reading reading = new Reading();
    private int last = -1;

    Fps() {
        super("fps", Icon.FPS, Category.INFO, new Place(false, false, 16, 16));
        reading.detail("FPS");
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        int now = client.getFps();
        if (now != last) {
            last = now;
            reading.value(Integer.toString(now));
        }
        size(reading.width(canvas) + 2 * canvas.px(SIDE_SPACE), canvas.px(CHIP));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        chip(canvas);
        reading.draw(canvas, left + canvas.px(SIDE_SPACE), top + height() / 2);
    }
}
