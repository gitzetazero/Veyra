// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.visual.Glow;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** The player jumps in from the side, turns over in the air, lands and says hello. */
final class Flip extends Act {
    private static final float GROUND = 760;

    private static final float[][] BALL = {
        {0, 0, 0.6F, 0},
        {0, 0, 0.35F, 0},
        {0, 0, -1.5F, 0.1F},
        {0, 0, -1.5F, -0.1F},
        {-1, -2, -1.7F, 0},
        {-1, -2, -1.7F, 0}
    };

    private static final float[][] CROUCH = {
        {3.4F, 0, 0.35F, 0},
        {3.2F, 0, 0.45F, 0},
        {3.2F, 0, 0.75F, 0.55F},
        {3.2F, 0, 0.75F, -0.55F},
        {0.4F, 4, -0.35F, 0.06F},
        {0.4F, 4, 0.30F, -0.06F}
    };

    Flip() {
        super("flip", 2500);
    }

    @Override
    float near(float moment) {
        return soft(moment, 1000, 1850);
    }

    @Override
    float aside(float moment) {
        return 0.58F * (1 - Math.clamp(moment / GROUND, 0, 1));
    }

    @Override
    float lift(float moment) {
        float time = Math.clamp(moment / GROUND, 0, 1);
        return 0.10F * (1 - time) + 1.30F * time * (1 - time);
    }

    @Override
    float turned(float moment) {
        // They look where they go, and then at whoever is there.
        return 62 * (1 - quick(moment, GROUND + 60, GROUND + 520));
    }

    @Override
    float shake(float moment) {
        float after = moment - GROUND;
        return after < 0 ? 0 : 0.007F * Mth.sin(after * 0.08F) * (float) Math.exp(-after / 90);
    }

    @Override
    void pose(ModelPart root, float moment, float seconds) {
        float flying = 1 - soft(moment, GROUND - 130, GROUND);
        float crouch = soft(moment, GROUND - 60, GROUND + 60) * (1 - soft(moment, GROUND + 220, GROUND + 560));
        float hello = soft(moment, 1300, 1560) * (1 - soft(moment, 2150, 2480));
        stand(root, 1 - Math.max(flying, crouch), seconds);
        add(root, BALL, flying * soft(moment, 40, 240));
        add(root, CROUCH, crouch);
        tumble(root, Mth.TWO_PI * soft(moment, 60, GROUND - 40));
        ModelPart arm = root.getChild("right_arm");
        arm.zRot += hello * (2.55F + 0.30F * Mth.sin(moment * 0.018F));
        root.getChild("head").zRot += hello * 0.10F;
    }

    @Override
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        // Where they have been, as long as they fly and a little more.
        for (int i = 0; i < 22; i++) {
            float before = moment - i * 16;
            float left = (1 - i / 22F) * (1 - soft(moment, GROUND, GROUND + 260));
            if (before <= 0 || left <= 0) {
                continue;
            }
            float x = middle + aside(before) * high;
            float y = ground - (lift(before) + 0.27F) * high;
            float side = high * (0.05F + 0.13F * left);
            int color = fade(i % 2 == 0 ? GREEN : BLUE, 0.55F * left);
            show(canvas, Glow.Shape.DISC, x, y, side, side, 0, color, color);
        }
        wave(canvas, (moment - GROUND) / 1000, middle, ground, high * 0.5F, GREEN);
        halo(canvas, near(moment), middle, high, seconds);
    }

    @Override
    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float after = (moment - GROUND) / 1000;
        flash(canvas, after, 0.30F, middle, ground, high * 0.40F, 0.35F);
        burst(canvas, after, middle, ground, ground, high, 24, 0.6F);
        // A wink of light next to the hand.
        float hello = (moment - 1560) / 520;
        if (hello > 0 && hello < 1) {
            float side = high * 0.07F * Mth.sin(hello * Mth.PI);
            int color = fade(WHITE, 1.8F * Mth.sin(hello * Mth.PI));
            show(canvas, Glow.Shape.SPARKLE, middle - high * 0.27F, high * 0.33F, side, side, 0, color, color);
        }
    }
}
