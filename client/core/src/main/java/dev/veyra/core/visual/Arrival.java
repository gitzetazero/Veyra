// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** Light around the player when they appear in a world, come back or are taken somewhere else. */
public final class Arrival extends Visual {
    /** Nobody walks this far between two moments of the game. */
    private static final double JUMP = 12 * 12;

    private static final Glow.Shape[] SHAPES = {Glow.Shape.SEAL, Glow.Shape.BEAM, Glow.Shape.BLOOM};

    private final Choice shape = has(new Choice("arrival_shape", "seal", "column", "flower"));
    private final Tint tint = has(new Tint(0));
    private final Level size = has(Level.percent("size"));
    private final Marks marks = new Marks();
    private final Sparks sparks = new Sparks(Glow.Shape.SPARKLE, -0.4F);
    private boolean here;
    private double lastX;
    private double lastY;
    private double lastZ;

    public Arrival() {
        super("arrival", Icon.ARRIVAL, Category.BODY);
    }

    @Override
    void forget() {
        here = false;
        marks.clear();
        sparks.clear();
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        boolean walked = player.distanceToSqr(lastX, lastY, lastZ) < JUMP;
        lastX = player.getX();
        lastY = player.getY();
        lastZ = player.getZ();
        if (here && walked) {
            return;
        }
        here = true;
        float now = Visuals.now();
        double up = player.getY() + 0.04;
        marks.add(
                SHAPES[shape.index()], player.getX(), up, player.getZ(), now, 1.8F, 2.4F * size.part(), tint.at(0.2F));
        marks.add(Glow.Shape.RIPPLE, player.getX(), up, player.getZ(), now, 1.1F, 3.4F * size.part(), tint.at(0.8F));
        for (int i = 0; i < 40; i++) {
            float turn = Mth.TWO_PI * i / 40;
            float far = 0.7F * Sparks.some() * size.part();
            sparks.add(
                    player.getX() + Mth.cos(turn) * far,
                    up,
                    player.getZ() + Mth.sin(turn) * far,
                    Sparks.around(0.3F),
                    1.6F * Sparks.some(),
                    Sparks.around(0.3F),
                    1.4F * Sparks.some(),
                    0.10F * Sparks.some(),
                    tint.at(i / 40F));
        }
    }

    @Override
    void draw(Glow glow, View view) {
        marks.draw(glow, view);
        sparks.draw(glow, view);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float gone = Mth.frac(Visuals.now() / 2.2F);
        float out = 1 - (1 - gone) * (1 - gone) * (1 - gone);
        float wide = height * 0.8F * (0.25F + 0.75F * out) * size.part();
        float middle = x + width / 2F;
        float ground = y + height * 0.72F;
        int one = Glow.fade(tint.at(0), 2 * (1 - gone));
        int two = Glow.fade(tint.at(1), 2 * (1 - gone));
        if (shape.index() == 1) {
            float thin = canvas.px(26) * (1 - gone);
            Glow.show(canvas, Glow.Shape.BEAM, middle - thin, y, 2 * thin, ground - y, 0, one, two);
        } else {
            Glow.show(
                    canvas,
                    SHAPES[shape.index()],
                    middle - wide,
                    ground - wide * 0.36F,
                    2 * wide,
                    wide * 0.72F,
                    0.25F * out,
                    one,
                    two);
        }
        for (int i = 0; i < 12; i++) {
            float small = canvas.px(6) * (1 - gone);
            float at = Mth.sin(i * 2.4F) * wide * 0.7F;
            float up = gone * height * 0.6F * (0.5F + 0.5F * Mth.frac(i * 0.618F));
            int color = Glow.fade(tint.at(i / 12F), 2 * (1 - gone));
            Glow.show(
                    canvas,
                    Glow.Shape.SPARKLE,
                    middle + at - small,
                    ground - up - small,
                    2 * small,
                    2 * small,
                    0,
                    color,
                    color);
        }
    }
}
