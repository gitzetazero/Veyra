// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;

/** Wings of light on the player's back. */
public final class Wings extends Visual {
    private static final float LONG = 1.7F;

    private final Tint tint = has(new Tint(0));
    private final Level size = has(Level.percent("size"));
    private final Level speed = has(Level.percent("speed"));
    private float beat;
    private float open;

    public Wings() {
        super("wings", Icon.WINGS, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float moment = Visuals.now() * 0.4F * speed.part();
        float tall = height * 0.72F * Math.min(1.2F, size.part());
        float middle = x + width / 2F;
        float up = y + height * 0.56F - tall / 2;
        for (int way = -1; way <= 1; way += 2) {
            Glow.show(
                    canvas,
                    Glow.Shape.WING,
                    middle,
                    up + tall,
                    middle + way * tall,
                    up + tall,
                    middle + way * tall,
                    up,
                    middle,
                    up,
                    moment,
                    tint.at(0.2F),
                    tint.at(1),
                    tint.at(0.8F),
                    tint.at(0));
        }
        Person.stand(canvas, x + width / 2, y + height * 1.35F, height * 1.15F, 18);
    }

    @Override
    void draw(Glow glow, View view) {
        LocalPlayer player = view.player();
        boolean crouching = player.getPose() == Pose.CROUCHING;
        if (view.own() || player.isInvisible() || !crouching && player.getPose() != Pose.STANDING) {
            return;
        }
        boolean air = !player.onGround();
        open += ((air ? 1 : 0) - open) * Math.min(1, view.step() * 6);
        beat += view.step() * speed.part() * (2.1F + 5.5F * open);
        float turn = Mth.rotLerp(view.partial(), player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        // Backwards and to the player's left.
        float bx = Mth.sin(turn);
        float bz = -Mth.cos(turn);
        float lx = Mth.cos(turn);
        float lz = Mth.sin(turn);
        float behind = crouching ? 0.32F : 0.17F;
        float x = view.x(Mth.lerp(view.partial(), player.xo, player.getX())) + bx * behind;
        float y = view.y(Mth.lerp(view.partial(), player.yo, player.getY())) + (crouching ? 0.92F : 1.1F);
        float z = view.z(Mth.lerp(view.partial(), player.zo, player.getZ())) + bz * behind;
        float fold = 0.42F + (0.20F + 0.22F * open) * Mth.sin(beat) - 0.15F * open;
        float lean = 0.16F + 0.06F * Mth.cos(beat);
        float big = LONG * size.part();
        for (int way = -1; way <= 1; way += 2) {
            float ox = (lx * way * Mth.cos(fold) + bx * Mth.sin(fold)) * big;
            float oz = (lz * way * Mth.cos(fold) + bz * Mth.sin(fold)) * big;
            float ux = bx * lean * big;
            float uz = bz * lean * big;
            float rx = x + lx * way * 0.05F - 0.02F * ox - 0.34F * ux;
            float ry = y - 0.34F * big;
            float rz = z + lz * way * 0.05F - 0.02F * oz - 0.34F * uz;
            float moment = beat / Mth.TWO_PI;
            glow.corner(Glow.Shape.WING, rx, ry, rz, 0, 0, moment, tint.at(0.2F));
            glow.corner(Glow.Shape.WING, rx + ox, ry, rz + oz, 1, 0, moment, tint.at(1));
            glow.corner(Glow.Shape.WING, rx + ox + ux, ry + big, rz + oz + uz, 1, 1, moment, tint.at(0.8F));
            glow.corner(Glow.Shape.WING, rx + ux, ry + big, rz + uz, 0, 1, moment, tint.at(0));
        }
    }
}
