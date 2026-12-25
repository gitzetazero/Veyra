// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Util;

/** Clicks in the last second. */
public final class Clicks extends HudModule {
    private static final int BETWEEN = 12;

    private final Button left = new Button("veyra.clicks.left");
    private final Button right = new Button("veyra.clicks.right");

    Clicks() {
        super("clicks", Icon.CLICKS, Category.COMBAT, new Place(false, false, 16, 214));
    }

    public void left() {
        left.counter.add(Util.getMillis());
    }

    public void right() {
        right.counter.add(Util.getMillis());
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        left.name();
        right.name();
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        long now = Util.getMillis();
        left.count(now);
        right.count(now);
        int width = left.reading.width(canvas) + canvas.px(BETWEEN) + right.reading.width(canvas);
        size(width + 2 * canvas.px(SIDE_SPACE), canvas.px(CHIP));
    }

    @Override
    void draw(Canvas canvas, int x, int top) {
        chip(canvas);
        int middle = top + height() / 2;
        int at = x + canvas.px(SIDE_SPACE);
        left.reading.draw(canvas, at, middle);
        right.reading.draw(canvas, at + left.reading.width(canvas) + canvas.px(BETWEEN), middle);
    }

    private static final class Button {
        final Counter counter = new Counter();
        final Reading reading = new Reading();
        private final String name;
        private int last = -1;

        Button(String name) {
            this.name = name;
        }

        void name() {
            reading.detail(I18n.get(name));
        }

        void count(long now) {
            int clicks = counter.count(now);
            if (clicks != last) {
                last = clicks;
                reading.value(Integer.toString(clicks));
            }
        }
    }

    /** The moments of the last clicks, always in the same small list. */
    static final class Counter {
        private static final int SECOND = 1000;
        private final long[] moments = new long[64];
        private int first;
        private int count;

        void add(long now) {
            if (count == moments.length) {
                first = (first + 1) % moments.length;
                count--;
            }
            moments[(first + count) % moments.length] = now;
            count++;
        }

        int count(long now) {
            while (count > 0 && now - moments[first] >= SECOND) {
                first = (first + 1) % moments.length;
                count--;
            }
            return count;
        }
    }
}
