// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;

/** The game that the board at the side names, and how long the player has been in it. */
final class HypixelGame extends HudModule {
    private final Reading reading = new Reading();
    private String last = "";

    HypixelGame() {
        super("hypixel_game", Icon.GAME, Category.HYPIXEL, new Place(true, false, 16, 200));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        long seconds = Hypixel.seconds();
        String name = Hypixel.game();
        String text = String.format("%d:%02d", seconds / 60, seconds % 60);
        if (!text.equals(last)) {
            last = text;
            reading.value(text);
        }
        reading.detail(name.isEmpty() ? I18n.get("veyra.hypixel.lobby") : name);
    }

    @Override
    boolean shows() {
        return true;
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
