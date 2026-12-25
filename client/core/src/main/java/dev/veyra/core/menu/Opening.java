// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Scene;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * How one menu becomes the next. The window stays and changes its size, and only what is in it is new, so that nothing
 * disappears for a moment. A menu that has been open for a while takes no work.
 */
public final class Opening {
    private static final int MILLIS = 260;
    /** Longer than this without a menu and the next one starts from nothing. */
    private static final int APART = 200;

    /** How far below its place everything starts, in units of the game's interface. */
    private static final float RISE = 7;

    /** A window in units of the game's interface, between two whole ones while it changes. */
    public record Shape(float left, float top, float width, float height) {
        static Shape of(ScreenRectangle place) {
            return new Shape(place.left(), place.top(), place.width(), place.height());
        }

        Shape towards(Shape end, float way) {
            return new Shape(
                    left + (end.left - left) * way,
                    top + (end.top - top) * way,
                    width + (end.width - width) * way,
                    height + (end.height - height) * way);
        }

        Shape smaller(float part) {
            return new Shape(left + width * (1 - part) / 2, top + height * (1 - part) / 2, width * part, height * part);
        }
    }

    private static @Nullable Screen current;
    private static long since;
    private static long seen;
    /** Whether the menu before this one was already in front of a dark background. */
    private static boolean follows;

    private static @Nullable Shape first;
    private static @Nullable Shape shown;

    private static float visible = 1;

    private Opening() {}

    /** A menu is about to be drawn. */
    static void menu(Screen screen) {
        long now = Util.getMillis();
        if (screen != current) {
            boolean soon = now - seen < APART;
            follows = soon && current != null && !(current instanceof TitleScreen);
            first = follows ? shown : null;
            shown = null;
            current = screen;
            since = now;
        }
        seen = now;
    }

    /** From 0 to 1 while the menu opens, fast at first. */
    static float way() {
        float left = 1 - Math.min(1, (Util.getMillis() - since) / (float) MILLIS);
        return 1 - left * left * left;
    }

    /** How dark the background is, compared with how dark it has to be. */
    static float dark() {
        return follows ? 1 : way();
    }

    /** How visible the window itself is. */
    static float solid() {
        return first != null ? 1 : way();
    }

    /** The window as it has to be drawn now. */
    static Shape shape(ScreenRectangle place) {
        Shape end = Shape.of(place);
        float way = way();
        shown = first != null ? first.towards(end, way) : end.smaller(0.95F + 0.05F * way);
        return shown;
    }

    /** Draws what a menu has in it, arriving. */
    public static void contents(GuiGraphicsExtractor graphics, Runnable draw) {
        float way = way();
        if (way == 1) {
            draw.run();
            return;
        }
        part(graphics, way, (1 - way) * RISE, draw);
    }

    /** Draws something that is only partly visible, below its place. */
    public static void part(GuiGraphicsExtractor graphics, float amount, float below, Runnable draw) {
        float before = visible;
        visible = before * amount;
        graphics.pose().pushMatrix();
        graphics.pose().translate(0, below);
        try {
            draw.run();
        } finally {
            graphics.pose().popMatrix();
            visible = before;
        }
    }

    /** The same colour, as visible as what is being drawn. */
    public static int tint(int color) {
        return visible == 1 ? color : Math.round((color >>> 24) * visible) << 24 | color & 0xFFFFFF;
    }

    /** The background goes out of focus little by little. */
    public static int blur(int radius) {
        return radius < 1 || current == null || follows || Util.getMillis() - seen > APART || Scene.since() == 0
                ? radius
                : Math.max(1, Math.round(radius * way()));
    }
}
