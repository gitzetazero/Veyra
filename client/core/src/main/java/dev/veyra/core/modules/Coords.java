// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class Coords extends HudModule {
    private final Reading reading = new Reading();
    private BlockPos lastPlace;
    private Direction lastDirection;

    Coords() {
        super("coords", Icon.COORDS, Category.INFO, new Place(false, false, 16, 54));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        BlockPos place = player.blockPosition();
        if (!place.equals(lastPlace)) {
            lastPlace = place;
            reading.value(signed(place.getX()) + ", " + signed(place.getY()) + ", " + signed(place.getZ()));
        }
        Direction direction = player.getDirection();
        if (direction != lastDirection) {
            lastDirection = direction;
            reading.detail(I18n.get("veyra.facing." + direction.getSerializedName()));
        }
    }

    /** With a real minus sign, which is as wide as the digits. */
    private static String signed(int number) {
        return number < 0 ? "−" + Integer.toString(number).substring(1) : Integer.toString(number);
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
