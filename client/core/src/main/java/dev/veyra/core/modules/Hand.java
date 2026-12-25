// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Visuals;

/** Where the hand and what it holds are seen. */
public final class Hand extends Module {
    private final Level side = has(new Level("side", 0, -50, 50, 5, ""));
    private final Level height = has(new Level("height", 0, -50, 50, 5, ""));
    private final Level away = has(new Level("away", 0, -50, 50, 5, ""));
    private final Level size = has(Level.percent("size"));
    private final Level turn = has(new Level("turn", 0, -90, 90, 5, "°"));
    private final Level tilt = has(new Level("tilt", 0, -90, 90, 5, "°"));
    private final Level roll = has(new Level("roll", 0, -90, 90, 5, "°"));

    private final Level spin = has(new Level("spin", 0, -360, 360, 30, "°/s"));

    Hand() {
        super("hand", Icon.HAND, Category.HANDS);
    }

    /** `way` is 1 for the right hand and -1 for the left one. */
    public void move(PoseStack pose, int way) {
        pose.translate(way * side.value() / 100F, height.value() / 100F, -away.value() / 100F);
        // From where the hand is, so that it does not go to the middle of the screen.
        pose.translate(way * 0.56F, -0.52F, -0.72F);
        pose.scale(size.part(), size.part(), size.part());
        pose.rotateDegrees(Axis.YP, way * (turn.value() + spin.value() * Visuals.now() % 360));
        pose.rotateDegrees(Axis.XP, tilt.value());
        pose.rotateDegrees(Axis.ZP, way * roll.value());
        pose.translate(way * -0.56F, 0.52F, 0.72F);
    }
}
