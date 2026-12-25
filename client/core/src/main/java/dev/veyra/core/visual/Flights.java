// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;

/** Light behind what has been thrown or shot: where it has been, never where it will go. */
public final class Flights extends Visual {
    private static final int MOST = 48;
    private static final double FAR = 80 * 80;
    private static final double APART = 0.3;

    private static final class Way {
        final double[] x = new double[MOST];
        final double[] y = new double[MOST];
        final double[] z = new double[MOST];
        final float[] when = new float[MOST];
        int first;
        int count;
        boolean over;

        void add(double nx, double ny, double nz, float now) {
            if (count > 0) {
                int last = (first + count - 1) % MOST;
                double moved = Mth.square(nx - x[last]) + Mth.square(ny - y[last]) + Mth.square(nz - z[last]);
                if (moved < APART * APART) {
                    return;
                }
                if (moved > 400) {
                    count = 0;
                }
            }
            if (count == MOST) {
                first = (first + 1) % MOST;
                count--;
            }
            int i = (first + count++) % MOST;
            x[i] = nx;
            y[i] = ny;
            z[i] = nz;
            when[i] = now;
        }
    }

    private final Choice which = has(new Choice("flight", "all", "pearls", "arrows"));
    private final Choice style = has(new Choice("flight_style", "ribbon", "stars", "bolt"));
    private final Tint tint = has(new Tint(2));
    private final Level length = has(Level.percent("length"));
    private final Toggle landing = has(new Toggle("landing_burst", true));
    private final Map<Integer, Way> ways = new HashMap<>();
    private final Sparks sparks = new Sparks(Glow.Shape.SPARKLE, 0.5F);
    private final Marks marks = new Marks();

    public Flights() {
        super("flights", Icon.FLIGHTS, Category.WORLD);
    }

    private boolean follows(Entity entity) {
        return entity instanceof Projectile
                && switch (which.index()) {
                    case 1 -> entity instanceof ThrownEnderpearl;
                    case 2 -> entity instanceof AbstractArrow;
                    default -> true;
                };
    }

    @Override
    void forget() {
        ways.clear();
        sparks.clear();
        marks.clear();
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        if (client.level == null) {
            return;
        }
        for (var entry : ways.entrySet()) {
            Way way = entry.getValue();
            Entity entity = client.level.getEntity(entry.getKey());
            boolean still =
                    entity == null || entity.isRemoved() || entity instanceof AbstractArrow arrow && still(arrow);
            if (!way.over && still && way.count > 0) {
                way.over = true;
                if (landing.on() && way.count > 3) {
                    land(way);
                }
            }
        }
    }

    private static boolean still(AbstractArrow arrow) {
        return arrow.getX() == arrow.xo && arrow.getY() == arrow.yo && arrow.getZ() == arrow.zo && arrow.tickCount > 2;
    }

    private void land(Way way) {
        int last = (way.first + way.count - 1) % MOST;
        double x = way.x[last];
        double y = way.y[last];
        double z = way.z[last];
        marks.add(Glow.Shape.RIPPLE, x, y + 0.05, z, Visuals.now(), 0.8F, 1.3F, tint.at(0.2F));
        for (int i = 0; i < 16; i++) {
            sparks.add(
                    x,
                    y,
                    z,
                    Sparks.around(1.6F),
                    1.2F * Sparks.some(),
                    Sparks.around(1.6F),
                    0.8F * Sparks.some(),
                    0.11F * Sparks.some(),
                    tint.at((float) Math.random()));
        }
    }

    @Override
    void draw(Glow glow, View view) {
        var level = view.client().level;
        if (level == null) {
            return;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (!follows(entity) || entity.distanceToSqr(view.x(), view.y(), view.z()) > FAR) {
                continue;
            }
            Way way = ways.computeIfAbsent(entity.getId(), id -> new Way());
            if (way.over) {
                continue;
            }
            double x = Mth.lerp(view.partial(), entity.xo, entity.getX());
            double y = Mth.lerp(view.partial(), entity.yo, entity.getY()) + entity.getBbHeight() / 2;
            double z = Mth.lerp(view.partial(), entity.zo, entity.getZ());
            int before = way.count;
            way.add(x, y, z, view.now());
            if (style.index() == 1 && way.count != before) {
                sparks.add(
                        x,
                        y,
                        z,
                        Sparks.around(0.3F),
                        Sparks.around(0.3F),
                        Sparks.around(0.3F),
                        0.9F * length.part() * Sparks.some(),
                        0.13F * Sparks.some(),
                        tint.at((float) Math.random()));
            }
        }
        float life = 0.8F * length.part();
        ways.values().removeIf(way -> {
            while (way.count > 0 && view.now() - way.when[way.first] > life) {
                way.first = (way.first + 1) % MOST;
                way.count--;
            }
            return way.count == 0;
        });
        if (style.index() != 1) {
            Glow.Shape shape = style.index() == 2 ? Glow.Shape.BOLT : Glow.Shape.RIBBON;
            float wide = style.index() == 2 ? 0.30F : 0.09F;
            for (Way way : ways.values()) {
                line(glow, view, way, life, shape, wide);
            }
        }
        marks.draw(glow, view);
        sparks.draw(glow, view);
    }

    private void line(Glow glow, View view, Way way, float life, Glow.Shape shape, float wide) {
        for (int i = 0; i + 1 < way.count; i++) {
            int a = (way.first + i) % MOST;
            int b = (way.first + i + 1) % MOST;
            float one = 1 - (view.now() - way.when[a]) / life;
            float two = 1 - (view.now() - way.when[b]) / life;
            float x = view.x(way.x[a]);
            float y = view.y(way.y[a]);
            float z = view.z(way.z[a]);
            view.streak(
                    glow,
                    shape,
                    x,
                    y,
                    z,
                    (float) (way.x[b] - way.x[a]),
                    (float) (way.y[b] - way.y[a]),
                    (float) (way.z[b] - way.z[a]),
                    wide * (0.35F + 0.65F * two),
                    view.now() % 1,
                    Glow.fade(tint.at(1 - one), one),
                    Glow.fade(tint.at(1 - two), two));
        }
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now() * 0.7F;
        float head = Mth.frac(now) * 1.35F;
        int parts = 26;
        for (int i = 0; i < parts; i++) {
            float back = (float) i / parts;
            float at = head - back * 0.45F * length.part();
            if (at < 0 || at > 1) {
                continue;
            }
            float px = x + at * width;
            float py = y + height * (0.85F - 2.6F * at * (1 - at) * 1.05F);
            float big = canvas.px(style.index() == 1 ? 9 : 7) * (1 - 0.7F * back);
            int color = Glow.fade(tint.at(back), 1 - back);
            Glow.show(
                    canvas,
                    style.index() == 1 ? Glow.Shape.SPARKLE : Glow.Shape.DISC,
                    px - big,
                    py - big,
                    2 * big,
                    2 * big,
                    0,
                    color,
                    color);
        }
    }
}
