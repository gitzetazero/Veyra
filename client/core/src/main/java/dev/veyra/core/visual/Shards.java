// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** A block that the player breaks comes apart in sparks. */
public final class Shards extends Visual {
    private static final int[] EXAMPLE = {0xFF6FE3F2, 0xFFFFD54A, 0xFF6BE38A};

    private final Toggle own = has(new Toggle("block_colors", true));
    private final Tint tint = has(new Tint(5));
    private final Level amount = has(Level.percent("amount"));
    private final Sparks sparks = new Sparks(Glow.Shape.SPARKLE, 3.5F);
    private final Marks marks = new Marks();

    public Shards() {
        super("shards", Icon.SHARDS, Category.WORLD);
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
            if (on()) {
                burst(pos, state.getMapColor(level, pos).col);
            }
        });
    }

    private void burst(BlockPos pos, int block) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        // As light, the colour of a dark block would not be seen.
        int bright = Colors.mix(0xFF000000 | block, 0xFFFFFFFF, 0.35F);
        int count = Math.round(22 * amount.part());
        for (int i = 0; i < count; i++) {
            sparks.add(
                    x + Sparks.around(0.4F),
                    y + Sparks.around(0.4F),
                    z + Sparks.around(0.4F),
                    Sparks.around(1.8F),
                    2.2F * Sparks.some(),
                    Sparks.around(1.8F),
                    0.8F * Sparks.some(),
                    0.11F * Sparks.some(),
                    own.on() ? bright : tint.at((float) i / count));
        }
        marks.add(
                Glow.Shape.RIPPLE, x, pos.getY() + 0.05, z, Visuals.now(), 0.5F, 0.9F, own.on() ? bright : tint.at(0));
    }

    @Override
    void forget() {
        sparks.clear();
        marks.clear();
    }

    @Override
    void draw(Glow glow, View view) {
        marks.draw(glow, view);
        sparks.draw(glow, view);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float time = Visuals.now() / 1.2F;
        float gone = Mth.frac(time);
        int block = EXAMPLE[(int) time % EXAMPLE.length];
        int count = Math.round(22 * amount.part());
        for (int i = 0; i < count; i++) {
            float turn = i * 2.4F;
            float fast = 0.4F + 0.6F * Mth.frac(i * 0.618F);
            float px = x + width / 2F + Mth.cos(turn) * fast * gone * height * 0.8F;
            float py = y
                    + height * 0.55F
                    + (Mth.sin(turn) * fast * gone - 0.7F * gone + 1.1F * gone * gone) * height * 0.6F;
            float big = canvas.px(9) * (1 - gone);
            int color = Glow.fade(own.on() ? block : tint.at((float) i / count), 1.5F * (1 - gone));
            Glow.show(canvas, Glow.Shape.SPARKLE, px - big, py - big, 2 * big, 2 * big, 0, color, color);
        }
    }
}
