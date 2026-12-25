// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Lights that fly from what the player hits. */
public final class Hits extends Visual {
    private static final float RING = 0.38F;

    private final Choice shape = has(new Choice("hit", "stars", "lights", "ring"));
    private final Tint tint = has(new Tint(3));
    private final Level amount = has(Level.percent("amount"));
    private final Sparks stars = new Sparks(Glow.Shape.SPARKLE, 3.2F);
    private final Sparks lights = new Sparks(Glow.Shape.DISC, 5);
    private final Sparks streaks = new Sparks(Glow.Shape.STREAK, 7);
    private double x;
    private double y;
    private double z;
    private float when = -1;
    private float wide;

    public Hits() {
        super("hits", Icon.HITS, Category.HITS);
    }

    void hit(Entity entity) {
        x = entity.getX();
        y = entity.getY() + entity.getBbHeight() * 0.62;
        z = entity.getZ();
        wide = 0.55F + entity.getBbWidth();
        when = Visuals.now();
        if (shape.index() == 2) {
            return;
        }
        for (int i = 0; i < Math.round(9 * amount.part()); i++) {
            double angle = Math.random() * Math.PI * 2;
            float fast = 6.5F * Sparks.some();
            streaks.add(
                    x,
                    y,
                    z,
                    (float) Math.cos(angle) * fast,
                    (float) (Math.random() * 1.1 - 0.2) * fast,
                    (float) Math.sin(angle) * fast,
                    0.45F * Sparks.some(),
                    0.045F,
                    tint.at((float) Math.random()));
        }
        Sparks sparks = shape.index() == 0 ? stars : lights;
        int count = Math.round(16 * amount.part());
        for (int i = 0; i < count; i++) {
            double angle = Math.random() * Math.PI * 2;
            double rise = Math.random() * 1.7 - 0.6;
            float fast = 3.4F * Sparks.some();
            sparks.add(
                    x + Math.cos(angle) * entity.getBbWidth() * 0.4,
                    y,
                    z + Math.sin(angle) * entity.getBbWidth() * 0.4,
                    (float) Math.cos(angle) * fast,
                    (float) rise * fast * 0.8F,
                    (float) Math.sin(angle) * fast,
                    0.75F * Sparks.some(),
                    (shape.index() == 0 ? 0.20F : 0.11F) * Sparks.some(),
                    tint.at((float) Math.random()));
        }
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float moment = Mth.frac(Visuals.now() * 0.55F);
        float grown = 1 - (1 - moment) * (1 - moment);
        float wide = width * 0.42F * Math.min(1.2F, 1) * grown;
        float middle = x + width / 2F;
        float centre = y + height / 2F;
        if (shape.index() == 2) {
            wide = height * 0.46F * grown;
            Glow.show(
                    canvas,
                    Glow.Shape.RING,
                    middle - wide,
                    centre - wide,
                    2 * wide,
                    2 * wide,
                    moment,
                    Glow.fade(tint.at(0), 1.6F * (1 - moment)),
                    Glow.fade(tint.at(1), 1.6F * (1 - moment)));
        }
        int count = Math.round(16 * amount.part());
        for (int i = 0; i < count; i++) {
            float turn = i * 2.4F;
            float far = grown * height * (0.22F + 0.3F * Mth.frac(i * 0.618F));
            float big = canvas.px(shape.index() == 0 ? 11 : 6) * (1 - 0.6F * moment);
            int color = Glow.fade(tint.at(Mth.frac(i * 0.37F)), 1.5F * (1 - moment));
            Glow.show(
                    canvas,
                    shape.index() == 0 ? Glow.Shape.SPARKLE : Glow.Shape.DISC,
                    middle + Mth.cos(turn) * far * 1.5F - big,
                    centre + Mth.sin(turn) * far + moment * moment * canvas.px(20) - big,
                    2 * big,
                    2 * big,
                    0,
                    color,
                    color);
        }
    }

    @Override
    void forget() {
        when = -1;
        stars.clear();
        lights.clear();
        streaks.clear();
    }

    @Override
    void draw(Glow glow, View view) {
        float gone = (view.now() - when) / RING;
        if (when >= 0 && gone >= 0 && gone < 1) {
            float out = 1 - (1 - gone) * (1 - gone);
            float flash = 1 - 3 * gone;
            if (flash > 0) {
                view.facing(
                        glow,
                        Glow.Shape.DISC,
                        view.x(x),
                        view.y(y),
                        view.z(z),
                        wide * (0.5F + gone),
                        0,
                        Glow.fade(tint.at(0), flash * 0.8F));
            }
            float strong = (1 - gone) * (shape.index() == 2 ? 1 : 0.55F);
            view.facing(
                    glow,
                    Glow.Shape.RING,
                    view.x(x),
                    view.y(y),
                    view.z(z),
                    wide * (0.2F + 0.9F * out),
                    0,
                    Glow.fade(tint.at(gone), strong));
            if (shape.index() == 2) {
                float turn = 0.12F * gone;
                view.facing(
                        glow,
                        Glow.Shape.SEAL,
                        view.x(x),
                        view.y(y),
                        view.z(z),
                        wide * out,
                        turn,
                        Glow.fade(tint.at(1 - gone), strong * 0.8F));
            }
        }
        stars.draw(glow, view);
        lights.draw(glow, view);
        streaks.draw(glow, view);
    }
}
