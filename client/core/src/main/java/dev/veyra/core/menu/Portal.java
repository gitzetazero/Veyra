// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.visual.Glow;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** A door of light opens in the air, and the player walks out of it as if they came from far away. */
final class Portal extends Act {
    private static final float OPEN = 480;
    private static final float OUT = 1420;
    private static final float SHUT = 1800;

    Portal() {
        super("portal", 2500);
    }

    @Override
    boolean there(float moment) {
        return moment > OPEN - 40;
    }

    private static float way(float moment) {
        return soft(moment, OPEN - 40, OUT);
    }

    @Override
    float near(float moment) {
        return soft(moment, 1300, 2350);
    }

    @Override
    float size(float moment) {
        float way = way(moment);
        return 0.10F + 0.90F * way * way;
    }

    @Override
    float lift(float moment) {
        float left = 1 - way(moment);
        return 0.30F * left * left;
    }

    @Override
    float shake(float moment) {
        float after = moment - SHUT;
        return after < 0 ? 0 : 0.006F * Mth.sin(after * 0.08F) * (float) Math.exp(-after / 90);
    }

    @Override
    void pose(ModelPart root, float moment, float seconds) {
        float walks = 1 - soft(moment, OUT - 60, OUT + 220);
        stand(root, 1 - walks, seconds);
        float step = Mth.sin((moment - OPEN) / 1000 * 2 * Mth.TWO_PI) * walks;
        root.getChild("right_leg").xRot += 0.75F * step;
        root.getChild("left_leg").xRot -= 0.75F * step;
        root.getChild("right_arm").xRot -= 0.60F * step;
        root.getChild("left_arm").xRot += 0.60F * step;
        root.y -= Math.abs(step) * 0.8F;
        root.getChild("head").xRot += 0.22F * walks;
    }

    @Override
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float open = quick(moment, 0, OPEN) * (1 - soft(moment, OUT + 60, SHUT));
        // Once the picture gets closer, the door stays where it was.
        float floor = high * 0.90F;
        float centre = floor - high * 0.30F;
        if (open > 0) {
            float wide = high * 0.20F * open;
            float tall = high * 0.33F * Math.min(1, open * 1.35F);
            show(
                    canvas,
                    Glow.Shape.DISC,
                    middle,
                    centre,
                    wide * 2.7F,
                    tall * 1.9F,
                    0,
                    fade(BLUE, 0.55F * open),
                    VIOLET);
            for (int i = 0; i < 3; i++) {
                int color = fade(i == 0 ? VIOLET : i == 1 ? BLUE : WHITE, (i == 2 ? 0.75F : 1) * open);
                float part = 1.15F - 0.36F * i;
                show(canvas, Glow.Shape.DISC, middle, centre, wide * part, tall * part, 0, color, color);
            }
            // Waves that go to its middle.
            for (int i = 0; i < 4; i++) {
                float in = Mth.frac(moment / 700 + i / 4F);
                float part = 1.45F * (1 - in) + 0.1F;
                int color = fade(i % 2 == 0 ? GREEN : VIOLET, 1.2F * open * Mth.sin(in * Mth.PI));
                show(canvas, Glow.Shape.RING, middle, centre, wide * part, tall * part, 0, color, color);
            }
            // Its edge is not quiet.
            for (int i = 0; i < 26; i++) {
                float angle = i * 2.399F + moment * 0.0016F * (i % 2 == 0 ? 1 : 1.6F);
                float far = 1.12F + 0.22F * Mth.sin(moment * 0.006F + i * 1.7F);
                float side = high * (0.006F + 0.008F * Mth.frac(i * 0.37F));
                int color = fade(i % 3 == 0 ? WHITE : GREEN, 1.3F * open);
                show(
                        canvas,
                        i % 4 == 0 ? Glow.Shape.SPARKLE : Glow.Shape.DISC,
                        middle + Mth.cos(angle) * wide * far,
                        centre + Mth.sin(angle) * tall * far,
                        side,
                        side,
                        0,
                        color,
                        color);
            }
            show(
                    canvas,
                    Glow.Shape.DISC,
                    middle,
                    floor,
                    high * 0.34F * open,
                    high * 0.05F,
                    0,
                    fade(BLUE, open),
                    VIOLET);
        }
        wave(canvas, (moment - SHUT + 60) / 1000, middle, floor, high * 0.6F, BLUE);
        flash(canvas, (moment - SHUT + 60) / 1000, 0.45F, middle, centre, high * 0.8F, 1.3F);
        halo(canvas, near(moment), middle, high, seconds);
    }

    @Override
    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float centre = high * 0.60F;
        flash(canvas, moment / 1000, 0.35F, middle, centre, high * 0.30F, 1.5F);
        burst(canvas, (moment - SHUT + 60) / 1000, middle, centre, high * 0.92F, high, 26, 0.7F);
    }
}
