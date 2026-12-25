// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.visual.Glow;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * How the player comes to the first screen: down from the sky in a beam of light, onto one knee, and up again while the
 * picture gets closer.
 */
final class Landing extends Act {
    /** When the feet touch the ground, when the player starts to stand, and when everything is still. */
    private static final float GROUND = 420;

    private static final float STAND = 900;
    private static final float STILL = 1750;

    /** For each part: how much lower, how much further back, and its turns around x and z. */
    private static final float[][] FALLING = {
        {0, 0, 0.35F, 0},
        {0, 0, 0.12F, 0},
        {0, 0, -0.5F, 2.3F},
        {0, 0, 0.5F, -1.1F},
        {-3, -2, -0.75F, 0.05F},
        {0, 1, 0.45F, -0.05F}
    };

    private static final float[][] KNEELING = {
        {8.3F, -3, 0.75F, 0},
        {8.3F, -3, 0.55F, 0},
        {8.8F, -4, -0.22F, 0.18F},
        {8.8F, -2, 1.0F, -0.65F},
        {6.3F, 2.5F, 1.12F, 0.10F},
        {6.3F, 1.5F, -1.05F, -0.12F}
    };

    Landing() {
        super("landing", 2300);
    }

    @Override
    float near(float moment) {
        return soft(moment, STAND - 60, STILL + 140);
    }

    @Override
    float lift(float moment) {
        float time = Math.clamp(moment / GROUND, 0, 1);
        return 1.25F * (1 - time * time);
    }

    @Override
    float turned(float moment) {
        return (1 - Motion.ease(moment / (GROUND + 80))) * 300;
    }

    @Override
    float shake(float moment) {
        float after = moment - GROUND;
        return after < 0 ? 0 : 0.012F * Mth.sin(after * 0.075F) * (float) Math.exp(-after / 110);
    }

    @Override
    void pose(ModelPart root, float moment, float seconds) {
        float landed = quick(moment, GROUND, GROUND + 90);
        float kneel = landed * (1 - soft(moment, STAND, STILL));
        float fall = 1 - landed;
        stand(root, 1 - Math.max(fall, kneel), seconds);
        add(root, FALLING, fall);
        add(root, KNEELING, kneel);
        // The look is the last thing to rise.
        root.getChild("head").xRot += (landed * (1 - soft(moment, STAND + 200, STAND + 950)) - kneel) * KNEELING[0][2];
    }

    @Override
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float beam = Math.min(1, (moment + 320) / 320) * (1 - soft(moment, GROUND, GROUND + 620));
        if (beam > 0) {
            int foot = fade(BLUE, 0.8F * beam);
            show(canvas, Glow.Shape.DISC, middle, ground, high * 0.22F, high * 0.045F, 0, foot, foot);
            float wide = high * (0.10F + 0.10F * soft(moment, GROUND - 60, GROUND + 240));
            show(
                    canvas,
                    Glow.Shape.BEAM,
                    middle,
                    ground / 2,
                    wide * 1.9F,
                    ground / 2,
                    0,
                    fade(BLUE, 0.55F * beam),
                    VIOLET);
            show(
                    canvas,
                    Glow.Shape.BEAM,
                    middle,
                    ground / 2,
                    wide * 0.6F,
                    ground / 2,
                    0,
                    fade(GREEN, 0.9F * beam),
                    GREEN);
        }
        if (moment > 0 && moment < GROUND) {
            // The air that is left behind.
            for (int i = 0; i < 9; i++) {
                float side = (Mth.frac(i * 0.618F) - 0.5F) * high * 0.26F;
                float tall = high * (0.18F + 0.22F * Mth.frac(i * 0.37F));
                show(
                        canvas,
                        Glow.Shape.BEAM,
                        middle + side,
                        feet - high * 0.12F - tall,
                        high * 0.006F,
                        tall,
                        0,
                        fade(0xFFFFFFFF, 0.55F),
                        GREEN);
            }
        }
        float after = (moment - GROUND) / 1000;
        if (after > 0) {
            wave(canvas, after, middle, ground, high * 0.72F, GREEN);
            float cracks = 1 - after / 0.55F;
            if (cracks > 0) {
                for (int i = 0; i < 7; i++) {
                    crack(
                            canvas,
                            middle,
                            ground,
                            Mth.TWO_PI * (i + 0.35F * Mth.frac(i * 0.7F)) / 7,
                            high * (0.24F + 0.14F * Mth.frac(i * 0.41F)),
                            high * 0.05F,
                            i * 0.13F,
                            fade(GREEN, cracks));
                }
            }
        }
        halo(canvas, near(moment), middle, high, seconds);
    }

    @Override
    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float after = (moment - GROUND) / 1000;
        flash(canvas, after, 0.42F, middle, ground - high * 0.04F, high * 0.68F, 0.62F);
        burst(canvas, after, middle, ground, ground, high, 34, 1);
    }
}
