// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.menu.Stage;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Who is playing. It opens the accounts. */
public final class Chip extends Press {
    private static final int AIR = 16;
    private static final int HIGH = 44;
    private static final int FACE = 28;

    private final Label name = new Label(Type.TITLE);
    private final Motion over = new Motion(120, false);
    /** In the corner of the first screen, and not inside of a window. */
    private final boolean corner;

    private Chip(@Nullable Screen from, boolean corner) {
        super(
                Component.translatable("veyra.people"),
                () -> Minecraft.getInstance().gui.setScreen(new People(from)));
        this.corner = corner;
        if (corner) {
            settle();
        }
    }

    /** The one of the first screen. */
    public static Chip corner(Screen from) {
        return new Chip(from, true);
    }

    static Chip inside(Screen from) {
        return new Chip(from, false);
    }

    private void settle() {
        name.set(Stage.person().name());
        float unit = ModulesScreen.unit();
        int across = Math.round((FACE + 3 * 10) * unit) + name.width(unit);
        int air = Math.round(AIR * unit);
        put(Minecraft.getInstance().getWindow().getWidth() - air - across, air, across, Math.round(HIGH * unit));
    }

    @Override
    void draw(Canvas canvas) {
        if (corner) {
            settle();
        } else {
            name.set(Stage.person().name());
            name.limit(wide - canvas.px(FACE + 30));
        }
        over.go(isHovered());
        int quiet = corner ? Colors.CHIP : Colors.RAISED & 0xFFFFFF;
        canvas.round(left, top, wide, high, 7, Colors.mix(quiet, Colors.RAISED, over.smooth()));
        int face = canvas.px(FACE);
        int in = canvas.px(8);
        PlayerFaceExtractor.extractRenderState(
                canvas.graphics(),
                Stage.person().skin(),
                left + in,
                top + (high - face) / 2,
                face,
                canvas.seen(0xFFFFFFFF));
        canvas.text(name, left + in + face + canvas.px(10), top + high / 2, Colors.TEXT);
    }
}
