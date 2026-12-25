// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;

/** Something of light over the player's head. */
public final class Halo extends Visual {
    private static final int SIDES = 32;

    private final Choice shape = has(new Choice("halo", "ring", "seal", "hat"));
    private final Tint tint = has(new Tint(5));
    private final Level size = has(Level.percent("size"));

    public Halo() {
        super("halo", Icon.HALO, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now();
        float wide = height * 0.62F * size.part();
        float middle = x + width / 2F;
        float above = y + height * 0.24F;
        Person.stand(canvas, x + width / 2, y + height * 2.05F, height * 1.75F, 18);
        if (shape.index() == 2) {
            float low = above + wide * 0.16F;
            Glow.show(
                    canvas,
                    Glow.Shape.SOLID,
                    middle - wide,
                    low,
                    middle + wide,
                    low,
                    middle,
                    above - wide * 0.3F,
                    middle,
                    above - wide * 0.3F,
                    0,
                    Glow.fade(tint.at(0), 0.45F),
                    Glow.fade(tint.at(1), 0.45F),
                    tint.at(0.5F),
                    tint.at(0.5F));
            return;
        }
        float lean = 0.32F;
        Glow.show(
                canvas,
                shape.index() == 1 ? Glow.Shape.SEAL : Glow.Shape.RING,
                middle - wide,
                above - wide * lean,
                2 * wide,
                2 * wide * lean,
                now * 0.06F,
                tint.at(0),
                tint.at(1));
    }

    @Override
    void draw(Glow glow, View view) {
        LocalPlayer player = view.player();
        Pose pose = player.getPose();
        if (view.own() || player.isInvisible() || pose != Pose.STANDING && pose != Pose.CROUCHING) {
            return;
        }
        float x = view.x(Mth.lerp(view.partial(), player.xo, player.getX()));
        float y = view.y(Mth.lerp(view.partial(), player.yo, player.getY())) + player.getBbHeight();
        float z = view.z(Mth.lerp(view.partial(), player.zo, player.getZ()));
        float big = size.part();
        float now = view.now();
        switch (shape.index()) {
            case 0 -> {
                float lean = 0.24F;
                float turn = now * 0.7F;
                float wide = 0.52F * big;
                glow.flat(
                        Glow.Shape.RING,
                        x,
                        y + 0.22F + 0.025F * Mth.sin(now * 1.7F),
                        z,
                        wide,
                        lean * wide * Mth.cos(turn),
                        0,
                        0,
                        lean * wide * Mth.sin(turn),
                        wide,
                        0,
                        tint.at(0.2F));
            }
            case 1 -> {
                glow.ground(Glow.Shape.SEAL, x, y + 0.24F, z, 0.62F * big, now * 0.06F, tint.at(0.1F));
                glow.ground(Glow.Shape.RING, x, y + 0.34F, z, 0.32F * big, 0, Glow.fade(tint.at(0.8F), 0.7F));
            }
            default -> hat(glow, x, y, z, 0.62F * big, now);
        }
    }

    /** A cone, lighter at the point, with a bright edge. */
    private void hat(Glow glow, float x, float y, float z, float wide, float now) {
        float low = y - 0.01F;
        float high = low + 0.34F;
        for (int i = 0; i < SIDES; i++) {
            float a = Mth.TWO_PI * i / SIDES;
            float b = Mth.TWO_PI * (i + 1) / SIDES;
            int one = tint.at(0.5F + 0.5F * Mth.sin(a + now));
            int two = tint.at(0.5F + 0.5F * Mth.sin(b + now));
            float ax = x + wide * Mth.cos(a);
            float az = z + wide * Mth.sin(a);
            float bx = x + wide * Mth.cos(b);
            float bz = z + wide * Mth.sin(b);
            int top = Glow.fade(tint.at(0), 0.55F);
            glow.corner(Glow.Shape.SOLID, x, high, z, 0, 0, 0, top);
            glow.corner(Glow.Shape.SOLID, x, high, z, 1, 0, 0, top);
            glow.corner(Glow.Shape.SOLID, bx, low, bz, 1, 1, 0, Glow.fade(two, 0.38F));
            glow.corner(Glow.Shape.SOLID, ax, low, az, 0, 1, 0, Glow.fade(one, 0.38F));
            float half = 0.022F;
            glow.corner(Glow.Shape.RIBBON, ax, low - half, az, 0, 0, 0, one);
            glow.corner(Glow.Shape.RIBBON, bx, low - half, bz, 1, 0, 0, two);
            glow.corner(Glow.Shape.RIBBON, bx, low + half, bz, 1, 1, 0, two);
            glow.corner(Glow.Shape.RIBBON, ax, low + half, az, 0, 1, 0, one);
        }
    }
}
