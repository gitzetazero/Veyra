// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.mojang.blaze3d.platform.Window;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** A module that shows something while playing. Positions and sizes are in pixels of the screen. */
public abstract class HudModule extends Module {
    static final int CORNER = 7;
    static final int SIDE_SPACE = 10;
    static final int LINE = 24;
    static final int CHIP = 32;

    private final Place first;
    private Place place;
    private int x;
    private int y;
    private int width;
    private int height;

    HudModule(String id, Icon icon, Category category, Place first) {
        super(id, icon, category);
        this.first = first;
        this.place = first;
    }

    /** Looks at what has changed. Called on every tick of the game, 20 times a second. */
    void tick(Minecraft client, LocalPlayer player) {}

    /** Whether there is something to show now. */
    boolean shows() {
        return true;
    }

    /** Works out its size and tells it with {@link #size}. */
    abstract void measure(Minecraft client, LocalPlayer player, Canvas canvas);

    abstract void draw(Canvas canvas, int left, int top);

    final void size(int wide, int high) {
        width = wide;
        height = high;
    }

    final void show(Minecraft client, LocalPlayer player, Canvas canvas) {
        if (!shows()) {
            width = 0;
            return;
        }
        measure(client, player, canvas);
        Window window = client.getWindow();
        float unit = canvas.unit();
        x = Math.round(place.left(width / unit, window.getWidth() / unit) * unit);
        y = Math.round(place.top(height / unit, window.getHeight() / unit) * unit);
        draw(canvas, x, y);
    }

    @Override
    public final void preview(Canvas canvas, int left, int top, int wide, int high) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null) {
            super.preview(canvas, left, top, wide, high);
            return;
        }
        boolean before = Modules.moving();
        Modules.moving(true);
        if (!on()) {
            tick(client, player);
        }
        measure(client, player, canvas);
        x = left + (wide - width) / 2;
        y = top + (high - height) / 2;
        draw(canvas, x, y);
        Modules.moving(before);
    }

    final void chip(Canvas canvas) {
        canvas.round(x, y, width, height, CORNER, Colors.CHIP);
    }

    public final int x() {
        return x;
    }

    public final int y() {
        return y;
    }

    public final int width() {
        return width;
    }

    public final int height() {
        return height;
    }

    public final void move(int toX, int toY, float unit) {
        Window window = Minecraft.getInstance().getWindow();
        place = Place.at(
                toX / unit,
                toY / unit,
                width / unit,
                height / unit,
                window.getWidth() / unit,
                window.getHeight() / unit);
    }

    final Place place() {
        return place;
    }

    final void place(Place next) {
        place = next == null ? first : next;
    }
}
