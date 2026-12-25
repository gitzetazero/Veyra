// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Motion;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** What is seen when a totem saves somebody. */
public final class Totem extends Visual {
    private static final float LIFE = 1.6F;

    private final Choice shape = has(new Choice("totem", "burst", "phoenix", "column"));
    private final Tint tint = has(new Tint(5));
    private final Level amount = has(Level.percent("amount"));
    private final Toggle instead = has(new Toggle("instead_totem", true));
    private final Toggle item = has(new Toggle("no_totem_item", true));
    private final Sparks sparks = new Sparks(Glow.Shape.SPARKLE, 1.1F);
    private final Marks marks = new Marks();
    private double x;
    private double y;
    private double z;
    private float facing;
    private float when = -1;

    public Totem() {
        super("totem", Icon.TOTEM, Category.HITS);
    }

    /** Whether the game's own particles are left out. */
    public boolean instead() {
        return on() && instead.on();
    }

    /** Whether the totem that covers the whole screen is left out. */
    public boolean bare() {
        return on() && item.on();
    }

    public void pop(Entity entity) {
        x = entity.getX();
        y = entity.getY();
        z = entity.getZ();
        facing = entity.getYRot() * Mth.DEG_TO_RAD;
        when = Visuals.now();
        marks.add(Glow.Shape.RIPPLE, x, y + 0.03, z, when, 1.2F, 3.2F, tint.at(0.2F));
        if (shape.index() == 2) {
            marks.add(Glow.Shape.BEAM, x, y, z, when, LIFE, 2, tint.at(0));
        } else {
            marks.add(Glow.Shape.SEAL, x, y + 0.04, z, when, LIFE, 1.9F, tint.at(0.7F));
        }
        int count = Math.round(110 * amount.part());
        for (int i = 0; i < count; i++) {
            // Evenly to every side, as the seeds of a flower.
            float up = 1 - 2 * (i + 0.5F) / count;
            float turn = i * 2.39996F;
            float out = (float) Math.sqrt(1 - up * up);
            float fast = 4.6F * Sparks.some();
            sparks.add(
                    x,
                    y + entity.getBbHeight() * 0.55,
                    z,
                    Mth.cos(turn) * out * fast,
                    up * fast + 1.6F,
                    Mth.sin(turn) * out * fast,
                    1.5F * Sparks.some(),
                    0.17F * Sparks.some(),
                    tint.at((float) Math.random()));
        }
    }

    @Override
    void forget() {
        when = -1;
        sparks.clear();
        marks.clear();
    }

    @Override
    public void preview(Canvas canvas, int left, int top, int width, int height) {
        float moment = Mth.frac(Visuals.now() * 0.5F);
        float out = 1 - (1 - moment) * (1 - moment) * (1 - moment);
        float middle = left + width / 2F;
        float centre = top + height * 0.52F;
        float clear = Math.min(1, 2.4F * (1 - moment));
        if (shape.index() == 1) {
            float tall = height * 0.72F * out;
            for (int way = -1; way <= 1; way += 2) {
                Glow.show(
                        canvas,
                        Glow.Shape.WING,
                        middle,
                        centre + tall / 2,
                        middle + way * tall,
                        centre + tall / 2,
                        middle + way * tall,
                        centre - tall / 2,
                        middle,
                        centre - tall / 2,
                        moment,
                        Glow.fade(tint.at(0.2F), clear),
                        Glow.fade(tint.at(1), clear),
                        Glow.fade(tint.at(0.8F), clear),
                        Glow.fade(tint.at(0), clear));
            }
        } else if (shape.index() == 2) {
            float half = height * 0.26F;
            Glow.show(
                    canvas,
                    Glow.Shape.BEAM,
                    middle - half,
                    top,
                    2 * half,
                    height * 0.86F,
                    0,
                    Glow.fade(tint.at(0), clear),
                    Glow.fade(tint.at(1), clear));
        }
        int count = Math.round(40 * amount.part());
        for (int i = 0; i < count; i++) {
            float turn = i * 2.39996F;
            float far = out * height * 0.62F * (float) Math.sqrt((i + 0.5F) / count);
            float big = canvas.px(9) * (1 - 0.7F * moment);
            int color = Glow.fade(tint.at(Mth.frac(i * 0.37F)), clear);
            Glow.show(
                    canvas,
                    Glow.Shape.SPARKLE,
                    middle + Mth.cos(turn) * far * 1.5F - big,
                    centre + Mth.sin(turn) * far + moment * moment * canvas.px(18) - big,
                    2 * big,
                    2 * big,
                    0,
                    color,
                    color);
        }
    }

    @Override
    void draw(Glow glow, View view) {
        marks.draw(glow, view);
        sparks.draw(glow, view);
        float gone = (view.now() - when) / LIFE;
        if (when < 0 || gone < 0 || gone >= 1) {
            return;
        }
        float out = Motion.ease(gone);
        float px = view.x(x);
        float py = view.y(y) + 1;
        float pz = view.z(z);
        view.facing(
                glow, Glow.Shape.RING, px, py, pz, 0.4F + 2.4F * out, 0, Glow.fade(tint.at(gone), 0.55F * (1 - gone)));
        if (shape.index() == 1) {
            // Two large wings that open behind and go up.
            float big = 3.1F * out;
            float lx = Mth.cos(facing);
            float lz = Mth.sin(facing);
            float up = py - 0.9F + 1.5F * gone;
            float moment = gone * 0.6F;
            float clear = Math.min(1, 2 * (1 - gone));
            for (int way = -1; way <= 1; way += 2) {
                float ox = lx * way * big;
                float oz = lz * way * big;
                glow.corner(Glow.Shape.WING, px, up, pz, 0, 0, moment, Glow.fade(tint.at(0.2F), clear));
                glow.corner(Glow.Shape.WING, px + ox, up, pz + oz, 1, 0, moment, Glow.fade(tint.at(1), clear));
                glow.corner(Glow.Shape.WING, px + ox, up + big, pz + oz, 1, 1, moment, Glow.fade(tint.at(0.8F), clear));
                glow.corner(Glow.Shape.WING, px, up + big, pz, 0, 1, moment, Glow.fade(tint.at(0), clear));
            }
        }
    }
}
