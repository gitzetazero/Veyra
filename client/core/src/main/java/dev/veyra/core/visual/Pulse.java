// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.platform.Window;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** Each click in a menu leaves a wave. */
public final class Pulse extends Module {
    private static final int MOST = 8;
    private static final float LIFE = 0.55F;

    private record Click(float x, float y, float when) {}

    private final Level size = has(Level.percent("size"));
    private final Tint tint = has(new Tint(0));
    private final ArrayDeque<Click> clicks = new ArrayDeque<>();

    public Pulse() {
        super("pulse", Icon.PULSE, Category.SCREEN);
    }

    public void click(Minecraft client) {
        Window window = client.getWindow();
        if (clicks.size() == MOST) {
            clicks.removeFirst();
        }
        clicks.addLast(new Click(
                (float) (client.mouseHandler.getScaledXPos(window) * window.getGuiScale()),
                (float) (client.mouseHandler.getScaledYPos(window) * window.getGuiScale()),
                Visuals.now()));
    }

    public void draw(GuiGraphicsExtractor graphics) {
        float now = Visuals.now();
        clicks.removeIf(click -> now - click.when > LIFE);
        if (!on() || clicks.isEmpty()) {
            return;
        }
        graphics.nextStratum();
        Canvas canvas = Canvas.begin(graphics);
        for (Click click : clicks) {
            wave(canvas, click.x, click.y, (now - click.when) / LIFE);
        }
        canvas.end();
    }

    private void wave(Canvas canvas, float x, float y, float gone) {
        float big = canvas.px(46) * size.part();
        Glow.show(canvas, Glow.Shape.RIPPLE, x - big, y - big, 2 * big, 2 * big, gone, tint.at(0), tint.at(1));
        float left = (1 - gone) * (1 - gone);
        float out = big * 0.62F * (1 - left);
        for (int i = 0; i < 7; i++) {
            float turn = i * Mth.TWO_PI / 7 + 0.4F;
            float small = canvas.px(5) * left * size.part();
            Glow.show(
                    canvas,
                    Glow.Shape.SPARKLE,
                    x + Mth.cos(turn) * out - small,
                    y + Mth.sin(turn) * out - small,
                    2 * small,
                    2 * small,
                    0,
                    tint.at(i / 7F),
                    tint.at(i / 7F));
        }
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float time = Visuals.now() / 1.1F;
        int lap = (int) time;
        float gone = Mth.frac(time) / LIFE;
        if (gone < 1) {
            wave(
                    canvas,
                    x + width * (0.3F + 0.4F * (lap * 0.618F % 1)),
                    y + height * (0.35F + 0.3F * (lap * 0.377F % 1)),
                    gone);
        }
    }
}
