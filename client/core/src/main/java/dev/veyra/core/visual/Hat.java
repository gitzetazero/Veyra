// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** Something on the player's head, over whatever they wear. */
public final class Hat extends Module {
    private final Choice kind = has(new Choice("hat", "crown", "ears", "horns", "top", "phones", "sprout"));
    private final Tint tint = has(new Tint(5));
    private final Level size = has(Level.percent("size"));
    private @Nullable Figure figure;
    private int made = -1;

    public Hat() {
        super("hat", Icon.HAT, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        // Only the head and the shoulders.
        Person.live(canvas, x, y + height / 2, width, height * 2, 1.05F, 24, this);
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
        one = Colors.mix(one, two, 0.35F);
        int light = Colors.mix(one, 0xFFFFFFFF, 0.30F);
        int dark = 0xFF20242C;
        switch (kind.index()) {
            case 0 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        0,
                        0,
                        Pets.box(-4.4F, -2, -4.4F, 8.8F, 2, 0.8F, one),
                        Pets.box(-4.4F, -2, 3.6F, 8.8F, 2, 0.8F, one),
                        Pets.box(-4.4F, -2, -3.6F, 0.8F, 2, 7.2F, one),
                        Pets.box(3.6F, -2, -3.6F, 0.8F, 2, 7.2F, one),
                        Pets.box(-4.4F, -4, -4.4F, 1.6F, 2, 0.8F, light),
                        Pets.box(2.8F, -4, -4.4F, 1.6F, 2, 0.8F, light),
                        Pets.box(-4.4F, -4, 3.6F, 1.6F, 2, 0.8F, light),
                        Pets.box(2.8F, -4, 3.6F, 1.6F, 2, 0.8F, light),
                        Pets.box(-1, -4.8F, -4.4F, 2, 2.8F, 0.8F, light),
                        Pets.box(-1, -4.8F, 3.6F, 2, 2.8F, 0.8F, light),
                        Pets.box(-4.4F, -4.8F, -1, 0.8F, 2.8F, 2, light),
                        Pets.box(3.6F, -4.8F, -1, 0.8F, 2.8F, 2, light),
                        Pets.box(-0.7F, -1.7F, -4.7F, 1.4F, 1.4F, 0.4F, two),
                        Pets.box(-3.2F, -1.5F, -4.6F, 1, 1, 0.3F, two),
                        Pets.box(2.2F, -1.5F, -4.6F, 1, 1, 0.3F, two));
            case 1 ->
                maker.part(
                                "right_wing",
                                "all",
                                -2.7F,
                                0,
                                0,
                                Pets.box(-1.7F, -2, -0.6F, 3.4F, 2, 1.4F, one),
                                Pets.box(-1.2F, -3.4F, -0.6F, 2.4F, 1.4F, 1.4F, one),
                                Pets.box(-0.6F, -4.4F, -0.6F, 1.2F, 1, 1.4F, one),
                                Pets.box(-0.9F, -2.6F, -0.8F, 1.8F, 2.2F, 0.3F, 0xFFFFB3C6))
                        .part(
                                "left_wing",
                                "all",
                                2.7F,
                                0,
                                0,
                                Pets.box(-1.7F, -2, -0.6F, 3.4F, 2, 1.4F, one),
                                Pets.box(-1.2F, -3.4F, -0.6F, 2.4F, 1.4F, 1.4F, one),
                                Pets.box(-0.6F, -4.4F, -0.6F, 1.2F, 1, 1.4F, one),
                                Pets.box(-0.9F, -2.6F, -0.8F, 1.8F, 2.2F, 0.3F, 0xFFFFB3C6));
            case 2 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        0,
                        0,
                        Pets.box(-5.6F, 0.4F, -2.6F, 1.8F, 2, 2, two),
                        Pets.box(3.8F, 0.4F, -2.6F, 1.8F, 2, 2, two),
                        Pets.box(-6.8F, -1.4F, -2.5F, 1.8F, 2.4F, 1.8F, two),
                        Pets.box(5, -1.4F, -2.5F, 1.8F, 2.4F, 1.8F, two),
                        Pets.box(-7, -3.8F, -2.7F, 1.5F, 2.6F, 1.5F, one),
                        Pets.box(5.5F, -3.8F, -2.7F, 1.5F, 2.6F, 1.5F, one),
                        Pets.box(-6.6F, -5.6F, -3, 1.1F, 2, 1.1F, light),
                        Pets.box(5.5F, -5.6F, -3, 1.1F, 2, 1.1F, light));
            case 3 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        0,
                        0,
                        Pets.box(-6, -0.9F, -6, 12, 0.9F, 12, dark),
                        Pets.box(-3.8F, -8, -3.8F, 7.6F, 7.2F, 7.6F, dark),
                        Pets.box(-4, -2.6F, -4, 8, 1.7F, 8, one),
                        Pets.box(-1, -2.8F, -4.3F, 2, 2, 0.4F, two));
            case 4 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        0,
                        0,
                        Pets.box(-5.2F, -1, -0.8F, 10.4F, 1, 1.6F, dark),
                        Pets.box(-5.2F, 0, -0.7F, 0.9F, 3, 1.4F, dark),
                        Pets.box(4.3F, 0, -0.7F, 0.9F, 3, 1.4F, dark),
                        Pets.box(-5.7F, 2.4F, -2, 1.7F, 4, 4, dark),
                        Pets.box(4, 2.4F, -2, 1.7F, 4, 4, dark),
                        Pets.box(-6, 3, -1.4F, 0.4F, 2.8F, 2.8F, one),
                        Pets.box(5.6F, 3, -1.4F, 0.4F, 2.8F, 2.8F, one),
                        Pets.box(-3, -1.2F, -0.4F, 6, 0.3F, 0.8F, two));
            default ->
                maker.part(
                                "body",
                                "all",
                                0,
                                0,
                                0,
                                Pets.box(-0.4F, -4, -0.4F, 0.8F, 4, 0.8F, 0xFF4E9A4B),
                                Pets.box(-1.4F, -0.4F, -1.4F, 2.8F, 0.4F, 2.8F, 0xFF6B4A33))
                        .part(
                                "right_wing",
                                "body",
                                0,
                                -3.6F,
                                0,
                                Pets.box(-3.4F, -0.4F, -1.2F, 3.4F, 0.6F, 2.4F, one),
                                Pets.box(-4.2F, -0.4F, -0.7F, 0.8F, 0.6F, 1.4F, two))
                        .part(
                                "left_wing",
                                "body",
                                0,
                                -3.6F,
                                0,
                                Pets.box(0, -0.4F, -1.2F, 3.4F, 0.6F, 2.4F, one),
                                Pets.box(3.4F, -0.4F, -0.7F, 0.8F, 0.6F, 1.4F, two));
        }
        return maker.make("hat");
    }

    private void move(Figure.Pose to, float now) {
        if (kind.index() == 1) {
            // One ear moves for a moment, now and then.
            float twitch = Math.max(0, Mth.sin(now * 1.1F) - 0.93F) * 14 * Mth.sin(now * 34);
            to.part("right_wing").zRot = -0.16F + 0.25F * twitch;
            to.part("left_wing").zRot = 0.16F;
        } else if (kind.index() == 5) {
            float wind = Mth.sin(now * 2.3F);
            to.part("body").zRot = 0.10F * wind;
            to.part("right_wing").zRot = 0.35F + 0.14F * wind;
            to.part("left_wing").zRot = -0.35F + 0.14F * wind;
        }
    }

    /** With the pose at the player's neck, upside down as the game's models are. */
    void submit(PoseStack pose, SubmitNodeCollector to, int light) {
        float now = Visuals.now();
        pose.pushPose();
        // The top of the hair.
        pose.translate(0, -8.4F / 16, 0);
        pose.scale(size.part(), size.part(), size.part());
        pose.translate(0, -1.5F, 0);
        figure().submit(pose, to, light, parts -> move(parts, now));
        pose.popPose();
    }
}
