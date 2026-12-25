// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/**
 * Light around the last one that the player hit, for a few seconds. The world covers it as it covers them, so that it
 * never says where somebody is behind a wall.
 */
public final class Target extends Visual {
    private static final float LAST = 4;
    private static final int PARTS = 40;
    private static final int SIDES = 40;

    private final Choice shape = has(new Choice("target", "helix", "ring", "seal", "orbits"));
    private final Tint tint = has(new Tint(3));
    private final Level size = has(Level.percent("size"));
    private final Level speed = has(Level.percent("speed"));
    private final Band band = new Band();
    private @Nullable LivingEntity who;
    private float when;

    public Target() {
        super("target", Icon.TARGET, Category.HITS);
    }

    void hit(LivingEntity entity) {
        who = entity;
        when = Visuals.now();
    }

    @Override
    void forget() {
        who = null;
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        if (who != null && (who.isRemoved() || who.isDeadOrDying() || Visuals.now() - when > LAST)) {
            who = null;
        }
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now() * speed.part();
        float middle = x + width / 2F;
        float wide = height * 0.30F * size.part();
        float lean = 0.30F;
        float high = y + height * (0.5F + 0.32F * Mth.sin(now * 2.2F));
        switch (shape.index()) {
            case 0, 3 -> {
                for (int line = 0; line < 2; line++) {
                    for (int i = 0; i < PARTS; i++) {
                        float back = (float) i / PARTS;
                        float turn = now * 5 - back * 3.4F + line * Mth.PI;
                        float up = shape.index() == 0
                                ? high - y - back * 0.8F * height * 0.32F * Mth.cos(now * 2.2F)
                                : height * (0.5F + (line == 0 ? 0.22F : -0.22F) * Mth.cos(turn));
                        float big = canvas.px(7) * (1 - 0.8F * back);
                        int color = Glow.fade(tint.at(back), (1 - back) * 0.7F);
                        Glow.show(
                                canvas,
                                Glow.Shape.DISC,
                                middle + Mth.cos(turn) * wide - big,
                                y + up + Mth.sin(turn) * wide * lean - big,
                                2 * big,
                                2 * big,
                                0,
                                color,
                                color);
                    }
                }
            }
            default ->
                Glow.show(
                        canvas,
                        shape.index() == 1 ? Glow.Shape.RING : Glow.Shape.SEAL,
                        middle - wide * 1.3F,
                        (shape.index() == 1 ? high : y + height * 0.72F) - wide * lean * 1.3F,
                        2.6F * wide,
                        2.6F * wide * lean,
                        now * 0.08F,
                        tint.at(0),
                        tint.at(1));
        }
    }

    @Override
    void draw(Glow glow, View view) {
        LivingEntity entity = who;
        if (entity == null || entity.isInvisible()) {
            return;
        }
        float gone = view.now() - when;
        float clear = Math.min(1, 6 * gone) * Math.min(1, 2 * (LAST - gone));
        if (clear <= 0) {
            return;
        }
        float now = view.now() * speed.part();
        float x = view.x(Mth.lerp(view.partial(), entity.xo, entity.getX()));
        float y = view.y(Mth.lerp(view.partial(), entity.yo, entity.getY()));
        float z = view.z(Mth.lerp(view.partial(), entity.zo, entity.getZ()));
        float tall = entity.getBbHeight();
        float wide = (0.28F + 0.62F * entity.getBbWidth()) * size.part();
        float wave = 0.5F + 0.5F * Mth.sin(now * 2.2F);
        switch (shape.index()) {
            case 0 -> {
                for (int line = 0; line < 2; line++) {
                    for (int i = 0; i < PARTS; i++) {
                        float back = (float) i / PARTS;
                        float moment = now - back * 0.75F;
                        float turn = moment * 5.5F + line * Mth.PI;
                        float px = x + Mth.cos(turn) * wide;
                        float py = y + (0.5F + 0.5F * Mth.sin(moment * 2.2F)) * tall;
                        float pz = z + Mth.sin(turn) * wide;
                        if (i == 0) {
                            view.facing(glow, Glow.Shape.DISC, px, py, pz, 0.20F, 0, Glow.fade(tint.at(0), clear));
                        }
                        band.through(px, py, pz, 0.075F * (1 - back), Glow.fade(tint.at(back), (1 - back) * clear));
                    }
                    band.draw(glow);
                }
            }
            case 1 -> {
                // A ring with a curtain of light that it leaves where it comes from.
                float high = y + wave * tall;
                float long2 = -0.42F * tall * Mth.cos(now * 2.2F);
                float out = wide * 1.02F;
                for (int i = 0; i < SIDES; i++) {
                    float a = Mth.TWO_PI * i / SIDES;
                    float b = Mth.TWO_PI * (i + 1) / SIDES;
                    float ax = x + Mth.cos(a) * out;
                    float az = z + Mth.sin(a) * out;
                    float bx = x + Mth.cos(b) * out;
                    float bz = z + Mth.sin(b) * out;
                    int one = tint.at(0.5F + 0.5F * Mth.sin(a + now));
                    int two = tint.at(0.5F + 0.5F * Mth.sin(b + now));
                    glow.corner(Glow.Shape.SOLID, ax, high, az, 0, 0, 0, Glow.fade(one, 0.42F * clear));
                    glow.corner(Glow.Shape.SOLID, bx, high, bz, 1, 0, 0, Glow.fade(two, 0.42F * clear));
                    glow.corner(Glow.Shape.SOLID, bx, high + long2, bz, 1, 1, 0, Glow.fade(two, 0));
                    glow.corner(Glow.Shape.SOLID, ax, high + long2, az, 0, 1, 0, Glow.fade(one, 0));
                    float half = 0.045F;
                    glow.corner(Glow.Shape.RIBBON, ax, high - half, az, 0, 0, 0, Glow.fade(one, clear));
                    glow.corner(Glow.Shape.RIBBON, bx, high - half, bz, 1, 0, 0, Glow.fade(two, clear));
                    glow.corner(Glow.Shape.RIBBON, bx, high + half, bz, 1, 1, 0, Glow.fade(two, clear));
                    glow.corner(Glow.Shape.RIBBON, ax, high + half, az, 0, 1, 0, Glow.fade(one, clear));
                }
            }
            case 2 -> {
                glow.ground(Glow.Shape.SEAL, x, y + 0.03F, z, wide * 2.1F, now * 0.08F, Glow.fade(tint.at(0), clear));
                glow.ground(
                        Glow.Shape.SEAL,
                        x,
                        y + tall + 0.25F,
                        z,
                        wide * 1.1F,
                        -now * 0.08F,
                        Glow.fade(tint.at(1), clear * 0.7F));
            }
            default -> {
                for (int line = 0; line < 3; line++) {
                    float lean = Mth.PI * line / 3;
                    for (int i = 0; i < PARTS; i++) {
                        float back = (float) i / PARTS;
                        float turn = (now - back * 0.55F) * 6 + line * 2.1F;
                        float out = Mth.cos(turn) * wide * 1.25F;
                        float px = x + Mth.cos(lean) * out;
                        float py = y + tall / 2 + Mth.sin(turn) * tall * 0.48F;
                        float pz = z + Mth.sin(lean) * out;
                        int color = Glow.fade(tint.at(line / 2F), (1 - back) * clear);
                        if (i == 0) {
                            view.facing(glow, Glow.Shape.SPARKLE, px, py, pz, 0.26F, 0, color);
                        }
                        band.through(px, py, pz, 0.055F * (1 - back), color);
                    }
                    band.draw(glow);
                }
            }
        }
    }
}
