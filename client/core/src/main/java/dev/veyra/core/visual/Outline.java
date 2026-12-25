// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The block that the player looks at. The light glides from one to another. */
public final class Outline extends Visual {
    private static final float OUT = 0.003F;

    private final Tint tint = has(new Tint(1));
    private final Level speed = has(Level.percent("speed"));
    private final Level light = has(Level.percent("light"));
    private final double[] now = new double[6];
    private final double[] next = new double[6];
    private boolean aimed;
    private float seen;

    public Outline() {
        super("outline", Icon.OUTLINE, Category.WORLD);
    }

    void aim(BlockOutlineRenderState state) {
        if (state.shape().isEmpty()) {
            return;
        }
        AABB box = state.shape().bounds().move(state.pos());
        next[0] = box.minX;
        next[1] = box.minY;
        next[2] = box.minZ;
        next[3] = box.maxX;
        next[4] = box.maxY;
        next[5] = box.maxZ;
        aimed = true;
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float half = height * 0.32F;
        float lean = half * 0.5F;
        float middle = x + width / 2F;
        float centre = y + height / 2F;
        float beat = 0.75F + 0.25F * Mth.sin(Visuals.now() * 2.4F * speed.part());
        int one = Glow.fade(tint.at(0), beat * light.part());
        int two = Glow.fade(tint.at(1), beat * light.part());
        // The two sides and the top of a block.
        side(canvas, middle, centre + lean, -half, lean, half, one, two);
        side(canvas, middle, centre + lean, half, lean, half, one, two);
        Glow.show(
                canvas,
                Glow.Shape.PANE,
                middle - half,
                centre - lean - lean / 2,
                middle,
                centre - lean / 2,
                middle + half,
                centre - lean - lean / 2,
                middle,
                centre - 2 * lean - lean / 2,
                0,
                one,
                one,
                one,
                one);
    }

    private static void side(Canvas canvas, float x, float y, float way, float lean, float half, int one, int two) {
        float top = y - lean - lean / 2;
        Glow.show(
                canvas,
                Glow.Shape.PANE,
                x,
                top + half * 1.15F,
                x + way,
                top - lean + half * 1.15F,
                x + way,
                top - lean,
                x,
                top,
                0,
                two,
                two,
                one,
                one);
    }

    @Override
    void forget() {
        seen = 0;
    }

    @Override
    void draw(Glow glow, View view) {
        double away = Math.abs(now[0] - next[0]) + Math.abs(now[1] - next[1]) + Math.abs(now[2] - next[2]);
        boolean jump = seen <= 0.01F || away > 8;
        double part = jump ? 1 : 1 - Math.exp(-view.step() * 22 * speed.part());
        for (int i = 0; i < 6; i++) {
            now[i] += (next[i] - now[i]) * part;
        }
        seen += ((aimed ? 1 : 0) - seen) * Math.min(1, view.step() * 14);
        aimed = false;
        if (seen <= 0.01F) {
            return;
        }
        float strong = seen * Math.min(1, light.part() * 0.8F) * (0.88F + 0.12F * (float) Math.sin(view.now() * 2.4F));
        int low = Glow.fade(tint.at(1), strong);
        int high = Glow.fade(tint.at(0), strong);
        float x0 = view.x(now[0]) - OUT;
        float y0 = view.y(now[1]) - OUT;
        float z0 = view.z(now[2]) - OUT;
        float x1 = view.x(now[3]) + OUT;
        float y1 = view.y(now[4]) + OUT;
        float z1 = view.z(now[5]) + OUT;
        side(glow, x0, z0, x1, z0, y0, y1, low, high);
        side(glow, x1, z0, x1, z1, y0, y1, low, high);
        side(glow, x1, z1, x0, z1, y0, y1, low, high);
        side(glow, x0, z1, x0, z0, y0, y1, low, high);
        cover(glow, x0, z0, x1, z1, y0, low);
        cover(glow, x0, z0, x1, z1, y1, high);
    }

    private static void side(Glow glow, float ax, float az, float bx, float bz, float y0, float y1, int low, int high) {
        glow.corner(Glow.Shape.PANE, ax, y0, az, 0, 0, 0, low);
        glow.corner(Glow.Shape.PANE, bx, y0, bz, 1, 0, 0, low);
        glow.corner(Glow.Shape.PANE, bx, y1, bz, 1, 1, 0, high);
        glow.corner(Glow.Shape.PANE, ax, y1, az, 0, 1, 0, high);
    }

    private static void cover(Glow glow, float x0, float z0, float x1, float z1, float y, int color) {
        glow.corner(Glow.Shape.PANE, x0, y, z0, 0, 0, 0, color);
        glow.corner(Glow.Shape.PANE, x1, y, z0, 1, 0, 0, color);
        glow.corner(Glow.Shape.PANE, x1, y, z1, 1, 1, 0, color);
        glow.corner(Glow.Shape.PANE, x0, y, z1, 0, 1, 0, color);
    }
}
