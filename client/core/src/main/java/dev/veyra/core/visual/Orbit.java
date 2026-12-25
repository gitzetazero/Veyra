// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Things that go around the player, each on its own way. */
public final class Orbit extends Visual implements Stage {
    private static final int BRIGHT = LightCoordsUtil.pack(15, 15);

    private final Choice kind = has(new Choice("orbit", "gems", "planets", "coins", "hearts", "swords"));
    private final Tint tint = has(new Tint(5));
    private final Level amount = has(new Level("pieces", 4, 1, 8, 1, ""));
    private final Level size = has(Level.percent("size"));
    private final Level speed = has(Level.percent("speed"));
    private @Nullable Figure figure;
    private int made = -1;

    public Orbit() {
        super("orbit", Icon.ORBIT, Category.BODY);
    }

    private Figure figure() {
        int wanted = 31 * Pets.key(tint) + kind.index();
        if (figure == null || made != wanted) {
            made = wanted;
            figure = make(tint.at(0), tint.at(1));
        }
        return figure;
    }

    private Figure make(int one, int two) {
        Figure.Maker maker = new Figure.Maker();
        one = Colors.mix(one, two, 0.30F);
        int light = Colors.mix(one, 0xFFFFFFFF, 0.45F);
        int dark = Colors.mix(two, 0xFF000000, 0.35F);
        switch (kind.index()) {
            case 0 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        -4,
                        0,
                        Pets.box(-1, -4, -1, 2, 1, 2, light),
                        Pets.box(-2, -3, -2, 4, 2, 4, one),
                        Pets.box(-2.5F, -1, -2.5F, 5, 1.5F, 5, one),
                        Pets.box(-2, 0.5F, -2, 4, 1.5F, 4, two),
                        Pets.box(-1.3F, 2, -1.3F, 2.6F, 1.2F, 2.6F, two),
                        Pets.box(-0.6F, 3.2F, -0.6F, 1.2F, 1, 1.2F, dark));
            case 1 ->
                maker.part(
                                "body",
                                "all",
                                0,
                                -4,
                                0,
                                Pets.box(-2, -3, -2, 4, 6, 4, one),
                                Pets.box(-3, -2, -2, 6, 4, 4, one),
                                Pets.box(-2, -2, -3, 4, 4, 6, one),
                                Pets.box(-2.5F, -2.5F, -2.5F, 5, 5, 5, Colors.mix(one, two, 0.4F)))
                        .part(
                                "ring",
                                "body",
                                0,
                                0,
                                0,
                                Pets.box(-5, -0.3F, -5, 10, 0.6F, 1, two),
                                Pets.box(-5, -0.3F, 4, 10, 0.6F, 1, two),
                                Pets.box(-5, -0.3F, -4, 1, 0.6F, 8, two),
                                Pets.box(4, -0.3F, -4, 1, 0.6F, 8, two));
            case 2 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        -4,
                        0,
                        Pets.box(-2, -3, -0.5F, 4, 6, 1, one),
                        Pets.box(-3, -2, -0.5F, 6, 4, 1, one),
                        Pets.box(-1.6F, -1.5F, -0.7F, 0.9F, 1.4F, 1.4F, dark),
                        Pets.box(-1, -0.1F, -0.7F, 0.9F, 1.2F, 1.4F, dark),
                        Pets.box(0.1F, -0.1F, -0.7F, 0.9F, 1.2F, 1.4F, dark),
                        Pets.box(0.7F, -1.5F, -0.7F, 0.9F, 1.4F, 1.4F, dark));
            case 3 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        -4,
                        0,
                        Pets.box(-3, -3, -0.9F, 2.4F, 1, 1.8F, one),
                        Pets.box(0.6F, -3, -0.9F, 2.4F, 1, 1.8F, one),
                        Pets.box(-3.6F, -2, -0.9F, 7.2F, 2, 1.8F, one),
                        Pets.box(-2.8F, 0, -0.9F, 5.6F, 1, 1.8F, one),
                        Pets.box(-1.8F, 1, -0.9F, 3.6F, 1, 1.8F, two),
                        Pets.box(-0.8F, 2, -0.9F, 1.6F, 1, 1.8F, two),
                        Pets.box(-2.8F, -1.9F, -1.1F, 1, 1, 0.3F, 0xFFFFFFFF));
            default ->
                maker.part(
                        "body",
                        "all",
                        0,
                        -5,
                        0,
                        Pets.box(-0.9F, -4, -0.3F, 1.8F, 7.5F, 0.6F, light),
                        Pets.box(-0.3F, -4, -0.5F, 0.6F, 7, 1, one),
                        Pets.box(-0.5F, 3.5F, -0.3F, 1, 1.2F, 0.6F, light),
                        Pets.box(-2, -4.8F, -0.6F, 4, 0.9F, 1.2F, two),
                        Pets.box(-0.4F, -7.4F, -0.4F, 0.8F, 2.6F, 0.8F, dark),
                        Pets.box(-0.7F, -8.2F, -0.7F, 1.4F, 1, 1.4F, two));
        }
        return maker.make("orbit");
    }

    private void turn(Figure.Pose to, float moment) {
        var body = to.part("body");
        switch (kind.index()) {
            case 1 -> {
                body.yRot = moment;
                to.part("ring").zRot = 0.35F;
            }
            case 4 -> body.zRot = 0.10F * Mth.sin(moment);
            default -> body.yRot = moment * 1.6F;
        }
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now() * speed.part();
        int count = amount.value();
        boolean front = false;
        // The ones behind the player are drawn before.
        for (int half = 0; half < 2; half++) {
            for (int i = 0; i < count; i++) {
                float angle = now * 1.1F + Mth.TWO_PI * i / count;
                boolean near = Mth.sin(angle) > 0;
                if (near != front) {
                    continue;
                }
                float px = x + width / 2F + Mth.cos(angle) * width * 0.32F;
                float py = y + height * 0.62F + Mth.sin(angle) * height * 0.13F;
                float block = height * 0.52F * size.part() * (1 + 0.15F * Mth.sin(angle));
                float moment = now * 1.4F + i;
                figure().show(canvas, px, py, block, 0, pose -> turn(pose, moment));
            }
            if (!front) {
                Person.live(canvas, x, y, width, height, 0.82F, 18, this);
            }
            front = true;
        }
    }

    private float height(int i, float now) {
        return 1.05F + 0.35F * Mth.sin(i * 2.4F) + 0.10F * Mth.sin(now * 1.7F + i);
    }

    @Override
    void draw(Glow glow, View view) {
        if (view.own() || view.player().isInvisible()) {
            return;
        }
        around(
                view,
                (i, x, y, z, moment) -> view.facing(
                        glow, Glow.Shape.DISC, x, y, z, 0.30F * size.part(), 0, Glow.fade(tint.at(0.3F), 0.5F)));
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector to, CameraRenderState camera, View view) {
        if (view.own() || view.player().isInvisible()) {
            return;
        }
        float block = 0.62F * size.part();
        around(view, (i, x, y, z, moment) -> {
            // The swords point outwards and everything else turns on itself.
            float turn = kind.index() == 4 ? moment * Mth.RAD_TO_DEG + 90 : 0;
            figure().submit(pose, to, x, y - block * 0.25F, z, turn, block, BRIGHT, parts -> turn(parts, moment * 2));
        });
    }

    private interface Piece {
        void at(int which, float x, float y, float z, float moment);
    }

    private void around(View view, Piece piece) {
        LocalPlayer player = view.player();
        float now = view.now() * speed.part();
        float x = view.x(Mth.lerp(view.partial(), player.xo, player.getX()));
        float y = view.y(Mth.lerp(view.partial(), player.yo, player.getY()));
        float z = view.z(Mth.lerp(view.partial(), player.zo, player.getZ()));
        int count = amount.value();
        for (int i = 0; i < count; i++) {
            float angle = now * 1.1F + Mth.TWO_PI * i / count;
            float far = 0.95F + 0.10F * Mth.sin(i * 1.9F);
            piece.at(i, x + Mth.cos(angle) * far, y + height(i, now), z + Mth.sin(angle) * far, angle);
        }
    }
}
