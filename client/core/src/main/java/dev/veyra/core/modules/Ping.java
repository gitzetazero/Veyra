// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;

/** The delay that the server itself measures and tells to every player. Nothing is sent to find it out. */
final class Ping extends HudModule {
    private final Reading reading = new Reading();
    private int last = -1;

    Ping() {
        super("ping", Icon.PING, Category.INFO, new Place(false, false, 124, 16));
        reading.detail("ms");
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        PlayerInfo info = player.connection.getPlayerInfo(player.getUUID());
        int now = info == null ? 0 : Math.max(0, info.getLatency());
        if (now != last) {
            last = now;
            reading.value(Integer.toString(now));
        }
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
