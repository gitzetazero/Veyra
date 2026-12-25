// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.visual.Glow;
import net.minecraft.client.model.geom.ModelPart;

/** The player leaves up to the sky, with a jump. */
final class Leap extends Act {
    private static final float JUMP = 300;

    private static final float[][] READY = {
        {4, 0, 0.25F, 0},
        {4, 0, 0.40F, 0},
        {4, 0, 0.95F, 0.30F},
        {4, 0, 0.95F, -0.30F},
        {0.5F, 4, -0.30F, 0.05F},
        {0.5F, 4, 0.25F, -0.05F}
    };

    private static final float[][] FLYING = {
        {0, 0, -0.45F, 0},
        {0, 0, 0.05F, 0},
        {0, 0, -0.10F, 2.75F},
        {0, 0, 0.35F, -0.25F},
        {0, 0, 0.30F, 0},
        {-2, -2, -0.60F, 0}
    };

    Leap() {
        super("leap", 900);
    }

    @Override
    boolean there(float moment) {
        return moment < 760;
    }

    @Override
    float near(float moment) {
        return 1 - 0.55F * soft(moment, 0, JUMP);
    }

    @Override
    float lift(float moment) {
        float time = Math.max(0, moment - JUMP) / 420;
        return 1.7F * time * time;
    }

    @Override
    void pose(ModelPart root, float moment, float seconds) {
        float ready = soft(moment, 0, JUMP - 60) * (1 - soft(moment, JUMP - 40, JUMP + 60));
        float flies = soft(moment, JUMP - 40, JUMP + 80);
        stand(root, 1 - Math.max(ready, flies), seconds);
        add(root, READY, ready);
        add(root, FLYING, flies);
    }

    @Override
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        halo(canvas, 1 - soft(moment, 0, JUMP), middle, high, seconds);
        float floor = Math.min(ground, high);
        float beam = quick(moment, JUMP - 40, JUMP + 60) * (1 - soft(moment, JUMP + 200, 880));
        if (beam > 0) {
            show(
                    canvas,
                    Glow.Shape.BEAM,
                    middle,
                    floor / 2,
                    high * 0.24F * beam,
                    floor / 2,
                    0,
                    fade(BLUE, 0.6F * beam),
                    VIOLET);
            show(
                    canvas,
                    Glow.Shape.BEAM,
                    middle,
                    floor / 2,
                    high * 0.08F * beam,
                    floor / 2,
                    0,
                    fade(GREEN, 0.9F * beam),
                    GREEN);
        }
        wave(canvas, (moment - JUMP) / 1000, middle, floor * 0.97F, high * 0.7F, GREEN);
    }

    @Override
    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float after = (moment - JUMP) / 1000;
        float floor = Math.min(ground, high) * 0.97F;
        flash(canvas, after, 0.35F, middle, floor, high * 0.55F, 0.5F);
        burst(canvas, after, middle, floor, floor, high, 26, 0.9F);
    }
}
