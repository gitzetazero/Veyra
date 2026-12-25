// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.visual.Glow;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Lightning falls three times on the same place, and with the last one the player is there. */
final class Storm extends Act {
    private static final float[] STRIKES = {0, 330, 700};
    private static final float COMES = 700;

    private static final float[][] CALLING = {
        {0, 0, -0.55F, 0},
        {0, 0, -0.10F, 0},
        {0, 0, -0.25F, 1.15F},
        {0, 0, -0.25F, -1.15F},
        {0, 0, 0.08F, 0.16F},
        {0, 0, -0.08F, -0.16F}
    };

    Storm() {
        super("storm", 2400);
    }

    @Override
    boolean there(float moment) {
        return moment > COMES;
    }

    @Override
    float near(float moment) {
        return soft(moment, 1250, 2250);
    }

    @Override
    float lift(float moment) {
        // They come floating, and go down with the last of the lightning.
        return 0.07F * (1 - soft(moment, 1150, 1480));
    }

    @Override
    float shake(float moment) {
        float sum = 0;
        for (float strike : STRIKES) {
            float after = moment - strike;
            if (after > 0) {
                sum += (strike == COMES ? 0.015F : 0.006F) * Mth.sin(after * 0.09F) * (float) Math.exp(-after / 120);
            }
        }
        return sum;
    }

    @Override
    void pose(ModelPart root, float moment, float seconds) {
        float calls = 1 - soft(moment, 1200, 1750);
        stand(root, 1 - calls, seconds);
        add(root, CALLING, calls);
    }

    @Override
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        for (int i = 0; i < STRIKES.length; i++) {
            strike(canvas, (moment - STRIKES[i]) / 1000, middle, ground, high, i);
        }
        flash(canvas, (moment - COMES) / 1000, 0.50F, middle, ground - high * 0.28F, high * 1.1F, 1);
        halo(canvas, near(moment), middle, high, seconds);
    }

    private static void strike(Canvas canvas, float after, float middle, float ground, float high, int which) {
        boolean last = which == STRIKES.length - 1;
        float lasts = last ? 0.55F : 0.24F;
        if (after <= 0) {
            return;
        }
        float left = 1 - after / lasts;
        if (left > 0) {
            // Lightning comes back once or twice before it goes.
            float beat = left * (0.55F + 0.45F * Math.abs(Mth.cos(after * 34)));
            int color = fade(which == 1 ? VIOLET : BLUE, 2.2F * beat);
            int white = fade(WHITE, 1.8F * beat);
            float bend = high * (which == 0 ? -0.10F : which == 1 ? 0.12F : 0.02F);
            float x = middle + bend;
            float y = ground * 0.45F;
            show(canvas, Glow.Shape.DISC, middle, 0, high * 0.7F, high * 0.22F, 0, fade(VIOLET, 1.2F * beat), BLUE);
            for (int side = 0; side < (last ? 3 : 1); side++) {
                float off = (side - 1) * high * 0.05F * (last ? 1 : 0);
                bolt(
                        canvas,
                        middle + bend * 2 + off * 4,
                        0,
                        x + off,
                        y,
                        high * 0.06F,
                        which + side * 0.3F,
                        color,
                        white);
                bolt(canvas, x + off, y, middle, ground, high * 0.06F, which + 0.5F + side * 0.3F, white, white);
            }
            for (int i = 0; i < 4; i++) {
                float way = 0.2F + 0.2F * i;
                float fromX = Mth.lerp(way, middle + bend * 2, middle);
                float toX = fromX + high * (i % 2 == 0 ? 0.20F : -0.20F) * (0.6F + 0.5F * Mth.frac(i * 0.37F + which));
                bolt(
                        canvas,
                        fromX,
                        ground * way,
                        toX,
                        ground * (way + 0.16F),
                        high * 0.03F,
                        i + which,
                        color,
                        color & 0xFFFFFF);
            }
            show(canvas, Glow.Shape.DISC, middle, ground, high * 0.34F, high * 0.07F, 0, white, color);
        }
        wave(canvas, after, middle, ground, high * (last ? 0.8F : 0.35F), last ? BLUE : VIOLET);
    }

    @Override
    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float after = (moment - COMES) / 1000;
        flash(canvas, moment / 1000, 0.20F, middle, ground, high * 0.30F, 0.6F);
        flash(canvas, (moment - STRIKES[1]) / 1000, 0.20F, middle, ground, high * 0.34F, 0.6F);
        burst(canvas, after, middle, ground - high * 0.05F, ground, high, 40, 1.1F);
        // What is left runs over the body for a while.
        float left = 1 - soft(moment, 1050, 1750);
        if (after > 0 && left > 0) {
            int turn = (int) (moment / 70);
            for (int i = 0; i < 5; i++) {
                float a = Mth.frac(turn * 0.618F + i * 0.377F);
                float b = Mth.frac(turn * 0.414F + i * 0.733F);
                float x = middle + (a - 0.5F) * high * 0.34F;
                float y = feet - high * (0.06F + 0.52F * b);
                float toX = x + (Mth.frac(a * 7.3F) - 0.5F) * high * 0.20F;
                float toY = y + (Mth.frac(b * 9.1F) - 0.5F) * high * 0.18F;
                bolt(canvas, x, y, toX, toY, high * 0.018F, i + turn % 7, fade(WHITE, 1.6F * left), fade(BLUE, left));
            }
        }
    }
}
