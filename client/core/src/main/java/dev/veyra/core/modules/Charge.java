// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** How ready the next strong hit is. */
final class Charge extends HudModule {
    private static final int WIDE = 120;
    private static final int HIGH = 16;
    private static final int THICK = 4;

    Charge() {
        super("charge", Icon.CHARGE, Category.COMBAT, new Place(false, true, 16, 92));
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        size(canvas.px(WIDE), canvas.px(HIGH));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        float ready =
                client.player.getAttackStrengthScale(client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        chip(canvas);
        int space = canvas.px(6);
        int thick = canvas.px(THICK);
        int full = width() - 2 * space;
        int y = top + (height() - thick) / 2;
        canvas.round(left + space, y, full, thick, 2, Colors.OFF);
        int done = Math.max(thick, Math.round(full * ready));
        canvas.round(left + space, y, done, thick, 2, ready >= 1 ? Colors.TEXT : Colors.MUTED);
    }
}
