// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.ArrayDeque;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** What each step leaves on the ground for a while. */
public final class Steps extends Visual {
    private static final int MOST = 40;
    private static final double LONG = 0.72;
    private static final Glow.Shape[] SHAPES = {Glow.Shape.STEP, Glow.Shape.RIPPLE, Glow.Shape.BLOOM};

    private record Step(double x, double y, double z, float turn, float when) {}

    private final Choice shape = has(new Choice("step", "boots", "drops", "flowers"));
    private final Tint tint = has(new Tint(1));
    private final Level length = has(new Level("lasts", 5, 1, 15, 1, " s"));
    private final Level size = has(Level.percent("size"));
    private final ArrayDeque<Step> steps = new ArrayDeque<>();
    private double x;
    private double z;
    private boolean left;

    public Steps() {
        super("steps", Icon.STEPS, Category.BODY);
    }

    @Override
    void forget() {
        steps.clear();
    }

    @Override
    void draw(Glow glow, View view) {
        LocalPlayer player = view.player();
        double dx = player.getX() - x;
        double dz = player.getZ() - z;
        double moved = dx * dx + dz * dz;
        if (moved > LONG * LONG) {
            if (player.onGround() && !player.isPassenger() && moved < 16) {
                float turn = (float) Mth.atan2(dx, dz);
                left = !left;
                double side = left ? 0.13 : -0.13;
                if (steps.size() == MOST) {
                    steps.removeFirst();
                }
                steps.addLast(new Step(
                        player.getX() + Mth.cos(turn) * side,
                        player.getY() + 0.02,
                        player.getZ() - Mth.sin(turn) * side,
                        turn,
                        view.now()));
            }
            x = player.getX();
            z = player.getZ();
        }
        float life = length.value();
        steps.removeIf(step -> view.now() - step.when > life);
        for (Step step : steps) {
            float gone = (view.now() - step.when) / life;
            float in = Math.min(1, 8 * (view.now() - step.when));
            float big = size.part()
                    * (shape.index() == 0 ? 0.26F : shape.index() == 1 ? 0.62F : 0.42F)
                    * (0.6F + 0.4F * in);
            float sin = Mth.sin(step.turn) * big;
            float cos = Mth.cos(step.turn) * big;
            glow.flat(
                    SHAPES[shape.index()],
                    view.x(step.x),
                    view.y(step.y),
                    view.z(step.z),
                    -cos,
                    0,
                    sin,
                    sin,
                    0,
                    cos,
                    shape.index() == 1 ? Math.min(0.99F, gone * 1.4F) : 0.2F,
                    Glow.fade(tint.at(gone), in * Math.min(1, 2 * (1 - gone))));
        }
    }

    @Override
    public void preview(Canvas canvas, int px, int py, int width, int height) {
        float now = Visuals.now() * 1.6F;
        for (int i = 0; i < 6; i++) {
            float at = (i + 1 - Mth.frac(now)) / 6;
            boolean one = ((int) Math.floor(now) + i) % 2 == 0;
            float big = canvas.px(17 * size.part());
            float middleX = px + width * (1 - at);
            float middleY = py + height * (one ? 0.40F : 0.62F);
            int color = Glow.fade(tint.at(at), Math.min(1, 5 * at) * (1 - at));
            // It walks to the right: the shape's own way is upwards.
            Glow.show(
                    canvas,
                    SHAPES[shape.index()],
                    middleX - big,
                    middleY - big,
                    middleX - big,
                    middleY + big,
                    middleX + big,
                    middleY + big,
                    middleX + big,
                    middleY - big,
                    shape.index() == 1 ? at : 0.2F,
                    color,
                    color,
                    color,
                    color);
        }
    }
}
