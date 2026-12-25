// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.visual.Glow;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** A line of light goes up from the ground and leaves the player made behind it. */
final class Hologram extends Act {
    private static final float FIRST = 180;
    private static final float MADE = 1220;

    /** Height of the player, as it is before the picture gets closer. */
    static final float TALL = 0.52F;

    Hologram() {
        super("hologram", 2300);
    }

    @Override
    boolean there(float moment) {
        return moment > FIRST;
    }

    @Override
    float near(float moment) {
        return soft(moment, 1330, 2200);
    }

    @Override
    float until(float moment) {
        return soft(moment, FIRST, MADE);
    }

    @Override
    void pose(ModelPart root, float moment, float seconds) {
        float asleep = 1 - soft(moment, MADE, MADE + 380);
        stand(root, 1 - asleep, seconds);
        root.getChild("head").xRot += 0.45F * asleep;
        // It wakes up with a small breath.
        float wakes = soft(moment, MADE, MADE + 200) * (1 - soft(moment, MADE + 250, MADE + 620));
        root.getChild("right_arm").zRot += 0.30F * wakes;
        root.getChild("left_arm").zRot -= 0.30F * wakes;
    }

    /** The line, and what it leaves around it. `part` is how high it is. */
    static void line(Canvas canvas, float part, float strong, float moment, float middle, float ground, float high) {
        if (strong <= 0) {
            return;
        }
        float tall = high * TALL;
        float y = ground - tall * part;
        show(canvas, Glow.Shape.DISC, middle, y, high * 0.26F, high * 0.012F, 0, fade(WHITE, 2 * strong), GREEN);
        show(canvas, Glow.Shape.DISC, middle, y, high * 0.34F, high * 0.07F, 0, fade(GREEN, 0.9F * strong), BLUE);
        for (int i = 0; i < 22; i++) {
            float way = Mth.frac(moment / 620 + i * 0.618F);
            float x = middle + (Mth.frac(i * 0.7549F) - 0.5F) * high * 0.40F;
            float side = high * (0.008F + 0.010F * Mth.frac(i * 0.53F));
            int color = fade(i % 2 == 0 ? GREEN : BLUE, 1.5F * strong * (1 - way));
            show(
                    canvas,
                    i % 3 == 0 ? Glow.Shape.GLYPH : Glow.Shape.DISC,
                    x,
                    y - high * 0.20F * way,
                    side,
                    side,
                    Mth.frac(i * 0.27F),
                    color,
                    color);
        }
    }

    /** The place that it comes from. */
    static void base(Canvas canvas, float strong, float moment, float middle, float ground, float high) {
        if (strong <= 0) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            float side = high * (0.25F + 0.07F * i);
            int color = fade(i == 0 ? GREEN : VIOLET, 1.3F * strong);
            show(canvas, Glow.Shape.RING, middle, ground, side, side * 0.24F, 0, color, color);
        }
        show(canvas, Glow.Shape.DISC, middle, ground, high * 0.30F, high * 0.06F, 0, fade(BLUE, strong), VIOLET);
        float up = high * TALL * 0.62F;
        show(canvas, Glow.Shape.BEAM, middle, ground - up, high * 0.24F, up, 0, fade(BLUE, 0.35F * strong), GREEN);
    }

    @Override
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float strong = quick(moment, 0, FIRST) * (1 - soft(moment, MADE + 60, MADE + 420));
        base(canvas, strong, moment, middle, ground, high);
        wave(canvas, (moment - MADE) / 1000, middle, ground, high * 0.55F, GREEN);
        flash(canvas, (moment - MADE) / 1000, 0.40F, middle, ground - high * TALL / 2, high * 0.7F, 1.2F);
        halo(canvas, near(moment), middle, high, seconds);
    }

    @Override
    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float strong = quick(moment, 0, FIRST) * (1 - soft(moment, MADE - 40, MADE + 160));
        line(canvas, until(moment), strong, moment, middle, ground, high);
    }
}
