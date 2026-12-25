// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The name and the life of the last one that the player hit. Some servers do not want it, so it says so. */
final class Rival extends HudModule {
    private static final int WIDE = 180;
    private static final int HIGH = 52;

    private final Label name = new Label(Type.TITLE);
    private final Label life = new Label(Type.DETAIL);
    private boolean there;
    private float part;

    Rival() {
        super("rival", Icon.RIVAL, Category.COMBAT, new Place(false, true, 16, 116));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        // Hypixel only allows showing what the game already shows.
        LivingEntity who = Hypixel.here() ? null : Fight.rival(6);
        there = who != null && !who.isInvisible();
        LivingEntity seen = there ? who : player;
        float now = Math.max(0, seen.getHealth());
        name.set(seen.getName().getString());
        life.set(String.format(Locale.getDefault(), "%.1f", now));
        part = Math.clamp(now / Math.max(1, seen.getMaxHealth()), 0, 1);
    }

    @Override
    boolean shows() {
        return there || Modules.moving();
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        size(canvas.px(WIDE), canvas.px(HIGH));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        chip(canvas);
        int space = canvas.px(SIDE_SPACE);
        int right = left + width() - space;
        int number = life.width(canvas.unit());
        name.limit(width() - 2 * space - number - canvas.px(8));
        canvas.text(name, left + space, top + canvas.px(18), Colors.TEXT);
        canvas.text(life, right - number, top + canvas.px(19), Colors.KNOB);
        int thick = canvas.px(4);
        int full = width() - 2 * space;
        int y = top + canvas.px(36);
        canvas.round(left + space, y, full, thick, 2, Colors.OFF);
        if (part > 0) {
            canvas.round(
                    left + space,
                    y,
                    Math.max(thick, Math.round(full * part)),
                    thick,
                    2,
                    part < 0.3F ? Colors.WARNING : Colors.TEXT);
        }
    }
}
