// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/** What is on the ground lies on it, turns in the air and floats on the water. */
public final class Loot extends Visual {
    /** Thinner than this and it is a drawing, not a block. */
    private static final double FLAT = 0.0625;

    private static final int[] RARITY = {0, 0xFFFFE26B, 0xFF6FE3F2, 0xFFD35BFF};

    /** How an item is: where it turns to and what it is on. */
    public record Way(float turn, boolean rests, boolean floats, float spin) {}

    public static final RenderStateDataKey<Way> WAY = RenderStateDataKey.create(() -> "How an item lies");

    private final Toggle lies = has(new Toggle("lies", true));
    private final Toggle rare = has(new Toggle("rare", true));
    private final Level size = has(Level.percent("size"));

    public Loot() {
        super("loot", Icon.LOOT, Category.WORLD);
    }

    public void look(ItemEntity item, ItemEntityRenderState state, float partial) {
        if (on() && lies.on()) {
            float turn = item.bobOffs * 57.3F * 2;
            state.setData(
                    WAY,
                    new Way(
                            turn,
                            item.onGround(),
                            item.isInWater(),
                            item.onGround() ? 0 : (item.getAge() + partial) * 17));
        } else {
            state.setData(WAY, null);
        }
    }

    /** Instead of going up and down and turning. */
    public void put(PoseStack pose, ItemEntityRenderState state, Way way) {
        var box = state.item.getModelBoundingBox();
        float big = size.part();
        boolean flat = box.getZsize() <= FLAT;
        if (way.floats) {
            float wave = Mth.sin(state.ageInTicks * 0.09F + state.bobOffset);
            pose.translate(0, 0.16F + 0.04F * wave, 0);
            pose.scale(big, big, big);
            pose.rotateDegrees(Axis.YP, way.turn + state.ageInTicks * 0.6F);
            pose.rotateDegrees(Axis.XP, (flat ? 90 : 0) + 7 * Mth.cos(state.ageInTicks * 0.07F + state.bobOffset));
            pose.rotateDegrees(Axis.ZP, 6 * wave);
        } else if (way.rests) {
            pose.translate(0, flat ? 0.02F + (float) box.getZsize() * 0.75F * (state.count - 1) : 0, 0);
            pose.scale(big, big, big);
            pose.translate(0, flat ? (float) box.getZsize() / 2 : -(float) box.minY, 0);
            pose.rotateDegrees(Axis.YP, way.turn);
            if (flat) {
                pose.rotateDegrees(Axis.XP, 90);
            }
        } else {
            pose.translate(0, 0.25F, 0);
            pose.scale(big, big, big);
            pose.rotateDegrees(Axis.YP, way.turn + way.spin * 0.6F);
            pose.rotateDegrees(Axis.XP, way.spin);
        }
        if (!flat || way.floats || !way.rests) {
            return;
        }
        // The middle of the drawing over the place where it is.
        pose.translate(0, -(float) (box.minY + box.maxY) / 2, 0);
    }

    private static int color(ItemStack item) {
        Rarity rarity = item.getRarity();
        return RARITY[rarity.ordinal() % RARITY.length];
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = Visuals.now();
        for (int i = 1; i < RARITY.length; i++) {
            float middle = x + width * (0.2F + 0.3F * (i - 1));
            float ground = y + height * (0.74F + 0.06F * (i % 2));
            float beat = 0.8F + 0.2F * Mth.sin(now * 2 + i);
            if (rare.on()) {
                float wide = canvas.px(38);
                Glow.show(
                        canvas,
                        Glow.Shape.DISC,
                        middle - wide,
                        ground - wide * 0.35F,
                        2 * wide,
                        wide * 0.7F,
                        0,
                        Glow.fade(RARITY[i], beat),
                        Glow.fade(RARITY[i], beat));
                float thin = canvas.px(12);
                Glow.show(
                        canvas,
                        Glow.Shape.BEAM,
                        middle - thin,
                        y + height * 0.12F,
                        2 * thin,
                        ground - y - height * 0.12F,
                        0,
                        Glow.fade(RARITY[i], beat),
                        Glow.fade(RARITY[i], beat));
            }
            int half = canvas.px(11 * size.part());
            canvas.round(
                    (int) middle - half,
                    (int) ground - half / 2 - canvas.px(3),
                    2 * half,
                    half,
                    4,
                    Colors.mix(RARITY[i], 0xFF20242C, 0.35F));
        }
    }

    @Override
    void draw(Glow glow, View view) {
        if (!rare.on() || view.client().level == null) {
            return;
        }
        for (var entity : view.client().level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item) || item.distanceToSqr(view.x(), view.y(), view.z()) > 32 * 32) {
                continue;
            }
            int color = color(item.getItem());
            if (color == 0) {
                continue;
            }
            float x = view.x(Mth.lerp(view.partial(), item.xo, item.getX()));
            float y = view.y(Mth.lerp(view.partial(), item.yo, item.getY()));
            float z = view.z(Mth.lerp(view.partial(), item.zo, item.getZ()));
            float beat = 0.75F + 0.25F * Mth.sin(view.now() * 2.2F + item.bobOffs);
            glow.ground(Glow.Shape.DISC, x, y + 0.03F, z, 0.55F, 0, Glow.fade(color, 0.55F * beat));
            glow.ground(Glow.Shape.RING, x, y + 0.03F, z, 0.36F, 0, Glow.fade(color, 0.5F * beat));
            view.standing(glow, Glow.Shape.BEAM, x, y, z, 0.16F, 1.5F, 0, Glow.fade(color, 0.7F * beat));
        }
    }
}
