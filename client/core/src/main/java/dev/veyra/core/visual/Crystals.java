// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.jspecify.annotations.Nullable;

/** The End's crystals with other shapes and colours. They are where they were and as large as they were. */
public final class Crystals extends Visual {
    private static final int BRIGHT = LightCoordsUtil.pack(15, 15);
    private static final double FAR = 48 * 48;

    /** What a cube turns to stand on one of its corners. */
    private static final float CORNER_X = 0.7854F;

    private static final float CORNER_Z = 0.6155F;

    private final Choice shape = has(new Choice("crystal", "gem", "atom", "star", "cube"));
    private final Tint tint = has(new Tint(2));
    private final Level speed = has(Level.percent("speed"));
    private final Toggle calm = has(new Toggle("calm", false));
    private final Toggle light = has(new Toggle("glow", true));
    private @Nullable Figure figure;
    private int made = -1;

    public Crystals() {
        super("crystals", Icon.CRYSTALS, Category.WORLD);
    }

    private Figure figure() {
        int wanted = 31 * Pets.key(tint) + shape.index();
        if (figure == null || made != wanted) {
            made = wanted;
            figure = make(tint.at(0), tint.at(1));
        }
        return figure;
    }

    private Figure make(int one, int two) {
        Figure.Maker maker = new Figure.Maker();
        int white = Colors.mix(one, 0xFFFFFFFF, 0.6F);
        switch (shape.index()) {
            case 0 -> {
                maker.part(
                        "body",
                        "all",
                        0,
                        -13,
                        0,
                        Pets.box(-4.5F, -4.5F, -4.5F, 9, 9, 9, white),
                        Pets.box(-4.9F, -3.4F, -3.4F, 9.8F, 6.8F, 6.8F, one),
                        Pets.box(-3.4F, -4.9F, -3.4F, 6.8F, 9.8F, 6.8F, one),
                        Pets.box(-3.4F, -3.4F, -4.9F, 6.8F, 6.8F, 9.8F, one));
                String[] shards = {"ring", "tail", "head"};
                for (int i = 0; i < 3; i++) {
                    float turn = i * Mth.TWO_PI / 3;
                    maker.part(
                            shards[i],
                            "all",
                            10.5F * Mth.cos(turn),
                            -13,
                            10.5F * Mth.sin(turn),
                            Pets.box(-1.3F, -1.3F, -1.3F, 2.6F, 2.6F, 2.6F, two));
                }
            }
            case 1 -> {
                maker.part(
                        "body",
                        "all",
                        0,
                        -13,
                        0,
                        Pets.box(-3, -3, -3, 6, 6, 6, white),
                        Pets.box(-3.6F, -2, -2, 7.2F, 4, 4, one),
                        Pets.box(-2, -3.6F, -2, 4, 7.2F, 4, one),
                        Pets.box(-2, -2, -3.6F, 4, 4, 7.2F, one));
                String[] rings = {"ring", "tail", "head"};
                for (int i = 0; i < 3; i++) {
                    int color = Colors.mix(one, two, i / 2F);
                    maker.part(
                            rings[i],
                            "all",
                            0,
                            -13,
                            0,
                            Pets.box(-9, -0.5F, -9, 18, 1, 1, color),
                            Pets.box(-9, -0.5F, 8, 18, 1, 1, color),
                            Pets.box(-9, -0.5F, -8, 1, 1, 16, color),
                            Pets.box(8, -0.5F, -8, 1, 1, 16, color),
                            Pets.box(-1.2F, -1.2F, -9.7F, 2.4F, 2.4F, 2.4F, white));
                }
            }
            case 2 ->
                maker.part(
                        "body",
                        "all",
                        0,
                        -13,
                        0,
                        Pets.box(-2.5F, -2.5F, -2.5F, 5, 5, 5, white),
                        Pets.box(-1.5F, -6.5F, -1.5F, 3, 13, 3, one),
                        Pets.box(-6.5F, -1.5F, -1.5F, 13, 3, 3, one),
                        Pets.box(-1.5F, -1.5F, -6.5F, 3, 3, 13, one),
                        Pets.box(-0.6F, -10, -0.6F, 1.2F, 20, 1.2F, two),
                        Pets.box(-10, -0.6F, -0.6F, 20, 1.2F, 1.2F, two),
                        Pets.box(-0.6F, -0.6F, -10, 1.2F, 1.2F, 20, two));
            default -> {
                maker.part("body", "all", 0, -13, 0, Pets.box(-3, -3, -3, 6, 6, 6, white));
                for (int i = 0; i < 2; i++) {
                    float out = i == 0 ? 5 : 7.5F;
                    int color = i == 0 ? one : two;
                    // Only the edges of the two cubes around it.
                    Figure.Box[] edges = new Figure.Box[12];
                    int n = 0;
                    for (int a = -1; a <= 1; a += 2) {
                        for (int b = -1; b <= 1; b += 2) {
                            edges[n++] = Pets.box(-out, a * out - 0.5F, b * out - 0.5F, 2 * out, 1, 1, color);
                            edges[n++] = Pets.box(a * out - 0.5F, -out, b * out - 0.5F, 1, 2 * out, 1, color);
                            edges[n++] = Pets.box(a * out - 0.5F, b * out - 0.5F, -out, 1, 1, 2 * out, color);
                        }
                    }
                    maker.part(i == 0 ? "ring" : "head", "all", 0, -13, 0, edges);
                }
            }
        }
        return maker.make("crystal");
    }

    private void move(Figure.Pose to, float now) {
        var body = to.part("body");
        body.yRot = now * 1.3F;
        body.xRot = 0;
        body.zRot = 0;
        switch (shape.index()) {
            case 0 -> {
                body.yRot = 0;
                to.part("all").yRot = now * 1.3F;
                body.xRot = CORNER_X;
                body.zRot = CORNER_Z;
                String[] shards = {"ring", "tail", "head"};
                for (int i = 0; i < 3; i++) {
                    var shard = to.part(shards[i]);
                    float turn = i * Mth.TWO_PI / 3 - now * 1.2F;
                    shard.x = 10.5F * Mth.cos(turn);
                    shard.z = 10.5F * Mth.sin(turn);
                    shard.y = -13 + 1.5F * Mth.sin(now * 2 + i * 2);
                    shard.xRot = CORNER_X;
                    shard.zRot = CORNER_Z;
                    shard.yRot = now * 2;
                }
            }
            case 1 -> {
                to.part("ring").xRot = now * 1.6F;
                to.part("tail").zRot = now * 1.3F;
                to.part("tail").xRot = 0.8F;
                to.part("head").yRot = now * 1.1F;
                to.part("head").zRot = 1 + now * 0.5F;
            }
            case 2 -> body.xRot = now * 0.7F;
            default -> {
                body.xRot = now;
                to.part("ring").yRot = now * 0.9F;
                to.part("ring").xRot = now * 0.7F;
                to.part("head").yRot = -now * 0.6F;
                to.part("head").zRot = now * 0.8F;
            }
        }
    }

    private float up(float ticks) {
        return calm.on() ? 0 : 0.18F + 0.18F * Mth.sin(ticks * 0.1F);
    }

    /** With the pose at the crystal's place. */
    public void submit(EndCrystalRenderState state, PoseStack pose, SubmitNodeCollector to) {
        float now = state.ageInTicks / 20 * speed.part();
        pose.pushPose();
        pose.translate(0, up(state.ageInTicks), 0);
        pose.rotateDegrees(Axis.XP, 180);
        pose.translate(0, -1.5F, 0);
        figure().submit(pose, to, BRIGHT, parts -> move(parts, now));
        pose.popPose();
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now();
        float size = height * 0.62F;
        float up = up(now * 20) * size * 0.8F;
        Glow.show(
                canvas,
                Glow.Shape.DISC,
                x + width / 2F - size,
                y + height * 0.5F - size - up,
                2 * size,
                2 * size,
                0,
                Glow.fade(tint.at(0), 0.4F),
                Glow.fade(tint.at(1), 0.4F));
        figure().show(
                        canvas,
                        x + width / 2F,
                        y + height * 0.98F - up,
                        size,
                        20,
                        parts -> move(parts, now * speed.part()));
    }

    @Override
    void draw(Glow glow, View view) {
        if (!light.on() || view.client().level == null) {
            return;
        }
        for (var entity : view.client().level.entitiesForRendering()) {
            if (entity instanceof EndCrystal crystal && crystal.distanceToSqr(view.x(), view.y(), view.z()) < FAR) {
                float ticks = crystal.time + view.partial();
                float beat = 0.8F + 0.2F * Mth.sin(ticks * 0.17F);
                float x = view.x(crystal.getX());
                float y = view.y(crystal.getY());
                float z = view.z(crystal.getZ());
                view.facing(
                        glow,
                        Glow.Shape.DISC,
                        x,
                        y + 0.8F + up(ticks),
                        z,
                        1.35F * beat,
                        0,
                        Glow.fade(tint.at(0.5F), 0.5F));
                glow.ground(Glow.Shape.DISC, x, y + 0.03F, z, 1.2F, 0, Glow.fade(tint.at(1), 0.45F * beat));
            }
        }
    }
}
