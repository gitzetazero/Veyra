// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;

/** How far the last hit went. It does not make any hit go further. */
final class Reach extends HudModule {
    private final Reading reading = new Reading();
    private float last = -1;

    Reach() {
        super("reach", Icon.REACH, Category.COMBAT, new Place(false, true, 16, 16));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        float far = Fight.fresh(5) ? Fight.reach() : 2.94F;
        if (far != last) {
            last = far;
            reading.value(String.format(Locale.getDefault(), "%.2f", far));
        }
        reading.detail(I18n.get("veyra.reach"));
    }

    @Override
    boolean shows() {
        return Modules.moving() || Fight.fresh(5);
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
