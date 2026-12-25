// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;

/** The keys that move the player. Each one turns white while it is pressed. */
final class Keys extends HudModule {
    private static final int SIDE = 40;
    private static final int GAP = 4;
    private static final int SPACE_BAR = 28;
    private static final int STEP = SIDE + GAP;
    private static final int WIDTH = 3 * SIDE + 2 * GAP;

    private static final class Key {
        final KeyMapping mapping;
        final int x;
        final int y;
        final Label label = new Label(Type.TITLE);
        final Motion pressed = new Motion(90, false);

        Key(KeyMapping mapping, int x, int y) {
            this.mapping = mapping;
            this.x = x;
            this.y = y;
        }
    }

    private List<Key> keys = List.of();
    private final Motion jump = new Motion(90, false);

    Keys() {
        super("keys", Icon.KEYS, Category.COMBAT, new Place(false, false, 16, 92));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        if (keys.isEmpty()) {
            Options options = client.options;
            keys = List.of(
                    new Key(options.keyUp, STEP, 0),
                    new Key(options.keyLeft, 0, STEP),
                    new Key(options.keyDown, STEP, STEP),
                    new Key(options.keyRight, 2 * STEP, STEP));
        }
        for (Key key : keys) {
            // The player may have changed it.
            String name = key.mapping.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
            key.label.set(name.length() > 3 ? name.substring(0, 3) : name);
        }
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        size(canvas.px(WIDTH), canvas.px(2 * STEP + SPACE_BAR));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        int side = canvas.px(SIDE);
        for (Key key : keys) {
            key.pressed.go(key.mapping.isDown());
            float on = key.pressed.smooth();
            int x = left + canvas.px(key.x);
            int y = top + canvas.px(key.y);
            canvas.round(x, y, side, side, CORNER, Colors.mix(Colors.CHIP, Colors.TEXT, on));
            int width = key.label.width(canvas.unit());
            canvas.text(
                    key.label, x + (side - width) / 2, y + side / 2, Colors.mix(Colors.TEXT, Colors.BACKGROUND, on));
        }
        jump.go(Minecraft.getInstance().options.keyJump.isDown());
        float on = jump.smooth();
        int y = top + canvas.px(2 * STEP);
        int high = canvas.px(SPACE_BAR);
        canvas.round(left, y, width(), high, CORNER, Colors.mix(Colors.CHIP, Colors.TEXT, on));
        int line = canvas.px(36);
        int thick = canvas.px(2);
        canvas.rect(
                left + (width() - line) / 2,
                y + (high - thick) / 2,
                line,
                thick,
                Colors.mix(Colors.TEXT, Colors.BACKGROUND, on));
    }
}
