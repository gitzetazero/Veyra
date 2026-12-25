// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** The edges of the screen beat when there is little life left. */
public final class Alert extends Module {
    private static final int BLOOD = 7;

    private final Level hearts = has(new Level("hearts", 4, 1, 10, 1, " ♥"));
    private final Level strength = has(Level.percent("strength"));
    private final Tint tint = has(new Tint(BLOOD));
    private float seen;
    private float last;

    public Alert() {
        super("alert", Icon.ALERT, Category.SCREEN);
    }

    public void draw(Canvas canvas, LocalPlayer player, int width, int height) {
        float now = Visuals.now();
        float step = Math.clamp(now - last, 0, 0.1F);
        last = now;
        float life = player.getHealth() / 2;
        float wanted = player.isAlive() && life <= hearts.value() ? 1 - 0.6F * life / hearts.value() : 0;
        seen += (wanted - seen) * Math.min(1, 4 * step);
        if (seen > 0.01F) {
            edges(canvas, 0, 0, width, height, seen, now);
        }
    }

    private void edges(Canvas canvas, int x, int y, int width, int height, float much, float now) {
        // Two beats and a rest, as a heart does.
        float time = Mth.frac(now * (0.7F + 0.5F * much));
        float beat =
                (float) (Math.exp(-60 * Mth.square(time - 0.12F)) + 0.7 * Math.exp(-60 * Mth.square(time - 0.38F)));
        int color = Glow.fade(tint.at(0.3F), Math.min(1, much * (0.35F + 0.5F * beat) * strength.part()));
        int none = color & 0xFFFFFF;
        float deep = height * (0.17F + 0.05F * beat);
        band(canvas, x, y, 0, width, deep, color, none);
        band(canvas, x + width, y + height, Mth.PI, width, deep, color, none);
        band(canvas, x, y + height, -Mth.HALF_PI, height, deep, color, none);
        band(canvas, x + width, y, Mth.HALF_PI, height, deep, color, none);
    }

    /** From an edge towards the middle, whichever edge it is. */
    private static void band(Canvas canvas, int x, int y, float turn, int length, float deep, int out, int in) {
        var pose = canvas.graphics().pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.rotate(turn);
        canvas.rect(0, 0, length, Math.round(deep), out, in);
        pose.popMatrix();
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        canvas.rect(x, y, width, height, 0xFF31404F, 0xFF24301F);
        edges(canvas, x, y, width, height, 0.9F, Visuals.now());
    }
}
