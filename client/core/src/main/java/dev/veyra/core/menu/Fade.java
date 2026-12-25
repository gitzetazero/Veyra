// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import net.minecraft.client.model.geom.ModelPart;

/** A line of light goes down over the player, and leaves nothing behind it. */
final class Fade extends Act {
    private static final float FIRST = 260;
    private static final float GONE = 880;

    Fade() {
        super("fade", 980);
    }

    @Override
    boolean there(float moment) {
        return moment < GONE;
    }

    @Override
    float near(float moment) {
        return 1 - soft(moment, 0, FIRST + 100);
    }

    @Override
    float until(float moment) {
        return 1 - soft(moment, FIRST, GONE);
    }

    @Override
    void pose(ModelPart root, float moment, float seconds) {
        float goes = soft(moment, 0, FIRST);
        stand(root, 1, seconds);
        root.getChild("head").xRot += 0.35F * goes;
    }

    @Override
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        halo(canvas, near(moment), middle, high, seconds);
        float strong = soft(moment, 60, FIRST) * (1 - soft(moment, GONE - 60, end));
        Hologram.base(canvas, strong, moment, middle, ground, high);
    }

    @Override
    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {
        float strong = soft(moment, FIRST - 120, FIRST) * (1 - soft(moment, GONE - 40, end));
        Hologram.line(canvas, until(moment), strong, moment, middle, ground, high);
    }
}
