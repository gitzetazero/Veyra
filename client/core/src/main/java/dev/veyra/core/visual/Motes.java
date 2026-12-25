// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.util.Mth;

/** Small lights in the air, all around. They are worked out from the time, so nothing is kept about them. */
public final class Motes extends Visual {
    private static final float ROOM = 18;
    private static final Glow.Shape[] SHAPES = {
        Glow.Shape.DISC, Glow.Shape.SPARKLE, Glow.Shape.FLAKE, Glow.Shape.GLYPH, Glow.Shape.STREAK
    };
    private static final int COMETS = 4;

    private final Choice shape = has(new Choice("shape", "lights", "stars", "snow", "glyphs", "comets"));
    private final Tint tint = has(new Tint(5));
    private final Level amount = has(Level.percent("amount"));
    private final Level size = has(Level.percent("size"));

    public Motes() {
        super("motes", Icon.MOTES, Category.WORLD);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now();
        for (int i = 0; i < 16; i++) {
            float along = Mth.frac(i * 0.618F + now * 0.012F * (1 + i % 3));
            float up = Mth.frac(i * 0.377F + (shape.index() == 2 ? now : -now) * 0.03F * (1 + i % 2));
            float big = canvas.px(9 + 7 * (i % 3)) * size.part();
            float seen = Mth.sin(up * Mth.PI) * (0.6F + 0.4F * Mth.sin(now * 2 + i * 1.7F));
            int color = Glow.fade(tint.at(i % 5 / 4F), seen);
            Glow.show(
                    canvas,
                    SHAPES[shape.index()],
                    x + along * width - big,
                    y + up * height - big,
                    2 * big,
                    2 * big,
                    0,
                    color,
                    color);
        }
    }

    private void comet(Glow glow, View view, float x, float y, float z, float turn, float which, float seen) {
        float long_ = (0.7F + 0.6F * which) * size.part();
        float ax = Mth.cos(turn) * long_;
        float ay = Mth.sin(turn * 1.7F) * long_ * 0.35F;
        float az = Mth.sin(turn) * long_;
        view.streak(
                glow,
                Glow.Shape.STREAK,
                x,
                y,
                z,
                ax,
                ay,
                az,
                0.06F * size.part(),
                0,
                Glow.fade(tint.at(1 - which), seen),
                Glow.fade(tint.at(which), seen));
    }

    @Override
    void draw(Glow glow, View view) {
        int count = Math.round(320 * amount.part());
        boolean falls = shape.index() == 2;
        float now = view.now();
        for (int i = 0; i < count; i++) {
            float a = View.part(i * 0.754877666F + 0.13F);
            float b = View.part(i * 0.569840291F + 0.57F);
            float c = View.part(i * 0.438579021F + 0.91F);
            float own = 6.2831853F * a;
            float x = View.near(a * ROOM + 0.5F * (float) Math.sin(now * 0.31F + 9 * b), view.x(), ROOM);
            float y = View.near(b * ROOM + (falls ? -0.75F : 0.12F) * now * (0.6F + 0.8F * c), view.y(), ROOM);
            float z = View.near(c * ROOM + 0.5F * (float) Math.cos(now * 0.27F + 7 * a), view.z(), ROOM);
            float away = (float) Math.sqrt(x * x + y * y + z * z) / (ROOM / 2);
            if (away >= 1 || away < 0.09F) {
                continue;
            }
            float seen = Math.min(1, (1 - away) * 3) * Math.min(1, (away - 0.09F) * 8);
            float beat = falls ? 1 : 0.55F + 0.45F * (float) Math.sin(now * (0.8F + b) + own);
            if (shape.index() == COMETS) {
                if (i % 2 == 0 && away > 0.25F) {
                    comet(glow, view, x, y, z, own + now * 0.05F, b, seen);
                }
                continue;
            }
            boolean glyph = SHAPES[shape.index()] == Glow.Shape.GLYPH;
            view.facing(
                    glow,
                    SHAPES[shape.index()],
                    x,
                    y,
                    z,
                    (glyph ? 0.17F : 0.06F) * size.part() + 0.05F * c * size.part(),
                    glyph ? View.part(now * 0.06F + a) : 0,
                    Glow.fade(tint.at(b), seen * beat));
        }
    }
}
