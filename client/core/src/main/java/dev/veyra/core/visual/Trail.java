// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** What the player leaves behind when moving. */
public final class Trail extends Visual implements Stage {
    private static final int MOST = 160;
    private static final float APART = 0.12F;
    private static final float[] HEIGHTS = {0.75F, 1.15F, 0.75F};
    private static final int COPIES_SHOWN = 3;
    /** How far each ribbon is from the middle of the body. */
    private static final float[] SIDES = {-0.34F, 0, 0.34F};

    private final Choice shape = has(new Choice("trail", "ribbons", "stars", "copies"));
    private final Tint tint = has(new Tint(2));
    private final Level length = has(Level.percent("length"));
    private final Copies copies = new Copies();
    private final Sparks sparks = new Sparks(Glow.Shape.SPARKLE, 0.25F);
    private final double[] x = new double[MOST];
    private final double[] y = new double[MOST];
    private final double[] z = new double[MOST];
    private final float[] when = new float[MOST];
    /** Towards the left of the body. */
    private final float[] leftX = new float[MOST];

    private final float[] leftZ = new float[MOST];
    private final Vector3f across = new Vector3f();
    private int first;
    private int count;

    public Trail() {
        super("trail", Icon.TRAIL, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now();
        if (shape.index() == 2) {
            Person.live(canvas, x + width / 5, y, width, height, 0.82F, 100, null);
            for (int i = 1; i <= COPIES_SHOWN; i++) {
                Copies.show(canvas, x + width / 5 - i * width / 7, y, width, height, 1 - i * 0.26F, tint);
            }
            return;
        }
        int parts = 28;
        boolean stars = shape.index() == 1;
        for (int line = 0; line < 3; line++) {
            for (int i = 0; i < (stars ? 9 : parts); i++) {
                float one = (float) i / parts;
                float two = (float) (i + 1) / parts;
                float high = canvas.px(6);
                if (stars) {
                    float at = Mth.frac(i / 9F + line * 0.13F + now * 0.05F);
                    float big = canvas.px(5 + 9 * at);
                    int color = Glow.fade(tint.at(at), at * (0.6F + 0.4F * Mth.sin(now * 5 + i * 2 + line)));
                    float middle = way(line, at, now) * height + y;
                    Glow.show(
                            canvas,
                            Glow.Shape.SPARKLE,
                            x + at * width * 0.9F - big,
                            middle - big,
                            2 * big,
                            2 * big,
                            0,
                            color,
                            color);
                    continue;
                }
                float from = y + way(line, one, now) * height;
                float to = y + way(line, two, now) * height;
                float ax = x + one * width * 0.9F;
                float bx = x + two * width * 0.9F;
                int a = Glow.fade(tint.at(one), one * one);
                int b = Glow.fade(tint.at(two), two * two);
                Glow.show(
                        canvas,
                        Glow.Shape.RIBBON,
                        ax,
                        from + high,
                        bx,
                        to + high,
                        bx,
                        to - high,
                        ax,
                        from - high,
                        0,
                        a,
                        b,
                        b,
                        a);
            }
        }
    }

    private static float way(int line, float along, float now) {
        return 0.5F + 0.2F * (line - 1) + 0.14F * Mth.sin(along * 7 + line * 1.4F - now * 2.2F);
    }

    @Override
    void forget() {
        count = 0;
        copies.clear();
        sparks.clear();
    }

    @Override
    void draw(Glow glow, View view) {
        LocalPlayer player = view.player();
        double px = Mth.lerp(view.partial(), player.xo, player.getX());
        double py = Mth.lerp(view.partial(), player.yo, player.getY());
        double pz = Mth.lerp(view.partial(), player.zo, player.getZ());
        float life = 0.9F * length.part();
        while (count > 0 && view.now() - when[first] > life) {
            first = (first + 1) % MOST;
            count--;
        }
        int last = (first + count + MOST - 1) % MOST;
        double moved = count == 0
                ? APART * APART
                : (px - x[last]) * (px - x[last]) + (py - y[last]) * (py - y[last]) + (pz - z[last]) * (pz - z[last]);
        if (moved > 64) {
            // Somewhere else: it does not go through the world.
            count = 0;
        } else if (moved >= APART * APART && !player.isInvisible()) {
            add(view, px, py, pz);
        }
        if (shape.index() == 0) {
            ribbons(glow, view, px, py, pz, life);
        }
        sparks.draw(glow, view);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector to, CameraRenderState camera, View view) {
        if (shape.index() == 2) {
            copies.submit(pose, to, view, camera, tint, 0.75F * length.part());
        } else {
            copies.clear();
        }
    }

    private void add(View view, double px, double py, double pz) {
        if (count == MOST) {
            first = (first + 1) % MOST;
            count--;
        }
        int i = (first + count) % MOST;
        x[i] = px;
        y[i] = py;
        z[i] = pz;
        when[i] = view.now();
        float turn = view.player().yBodyRot * Mth.DEG_TO_RAD;
        leftX[i] = Mth.cos(turn);
        leftZ[i] = Mth.sin(turn);
        count++;
        if (shape.index() == 1 && count > 1) {
            sparks.add(
                    px + Sparks.around(0.3F),
                    py + 0.1 + 1.5 * Math.random(),
                    pz + Sparks.around(0.3F),
                    Sparks.around(0.3F),
                    Sparks.around(0.3F),
                    Sparks.around(0.3F),
                    1.1F * length.part() * Sparks.some(),
                    0.13F * Sparks.some(),
                    tint.at((float) Math.random()));
        }
    }

    private void ribbons(Glow glow, View view, double px, double py, double pz, float life) {
        if (count < 2) {
            return;
        }
        for (int line = 0; line < HEIGHTS.length; line++) {
            float half = line == 1 ? 0.13F : 0.09F;
            float joinX = 0;
            float joinY = 0;
            float joinZ = 0;
            for (int i = 0; i < count; i++) {
                int a = (first + i) % MOST;
                int b = (first + i + 1) % MOST;
                boolean end = i == count - 1;
                float one = 1 - (view.now() - when[a]) / life;
                float two = end ? 1 : 1 - (view.now() - when[b]) / life;
                float ax = view.x(x[a]) + leftX[a] * SIDES[line];
                float ay = view.y(y[a]) + HEIGHTS[line] + wave(when[a], line);
                float az = view.z(z[a]) + leftZ[a] * SIDES[line];
                int turned = end ? a : b;
                float bx = view.x(end ? px : x[b]) + leftX[turned] * SIDES[line];
                float by = view.y(end ? py : y[b]) + HEIGHTS[line] + wave(end ? view.now() : when[b], line);
                float bz = view.z(end ? pz : z[b]) + leftZ[turned] * SIDES[line];
                int from = Glow.fade(tint.at(1 - one), one * near(ax, ay, az));
                int to = Glow.fade(tint.at(1 - two), two * near(bx, by, bz));
                // Across the way and across the look, so that it is never seen from its edge.
                across.set(bx - ax, by - ay, bz - az).cross(ax, ay, az);
                float long2 = across.lengthSquared();
                if (long2 > 1.0E-8F) {
                    across.mul((float) (half / Math.sqrt(long2)));
                    if (across.y < 0) {
                        across.negate();
                    }
                }
                float wide = 0.3F + 0.7F * one;
                float wider = 0.3F + 0.7F * two;
                float sx = across.x * wide;
                float sy = across.y * wide;
                float sz = across.z * wide;
                float ex = across.x * wider;
                float ey = across.y * wider;
                float ez = across.z * wider;
                if (i > 0) {
                    // It goes on from where the piece before ended.
                    sx = joinX;
                    sy = joinY;
                    sz = joinZ;
                }
                joinX = ex;
                joinY = ey;
                joinZ = ez;
                glow.corner(Glow.Shape.RIBBON, ax - sx, ay - sy, az - sz, 0, 0, 0, from);
                glow.corner(Glow.Shape.RIBBON, bx - ex, by - ey, bz - ez, 1, 0, 0, to);
                glow.corner(Glow.Shape.RIBBON, bx + ex, by + ey, bz + ez, 1, 1, 0, to);
                glow.corner(Glow.Shape.RIBBON, ax + sx, ay + sy, az + sz, 0, 1, 0, from);
            }
        }
    }

    private static float wave(float moment, int line) {
        return 0.09F * Mth.sin(moment * 5 + 2.1F * line);
    }

    /** It does not cover what the player sees. */
    private static float near(float x, float y, float z) {
        return Math.clamp((x * x + y * y + z * z - 1.2F) / 3, 0, 1);
    }
}
