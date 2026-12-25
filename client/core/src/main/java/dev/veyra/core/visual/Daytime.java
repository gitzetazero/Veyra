// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.util.Mth;

/** The hour that the player wants to see. The world's own does not change. */
public final class Daytime extends Module {
    private static final int HOUR = 1000;
    private static final int DAY = 24 * HOUR;
    /** The game starts to count the day at six in the morning. */
    private static final int FIRST = 6;

    private final Level hour = has(new Level("hour", 22, 0, 23, 1, ":00"));

    public Daytime() {
        super("daytime", Icon.DAYTIME, Category.WORLD);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float now = hour.value();
        float light = Math.clamp((Mth.sin((now - FIRST) / 12 * Mth.PI) + 0.25F) * 1.6F, 0, 1);
        boolean day = now >= FIRST && now < FIRST + 12;
        float along = (day ? now - FIRST : (now + 24 - FIRST - 12) % 24) / 12;
        float dusk = Math.max(0, 1 - Math.abs(light - 0.4F) * 2.6F);
        int low = Colors.mix(Colors.mix(0xFF141D33, 0xFFA9CCF2, light), 0xFFF0925A, 0.7F * dusk);
        canvas.rect(x, y, width, height, Colors.mix(0xFF070B18, 0xFF5B97E6, light), low);
        float big = height * 0.42F;
        float atX = x + width * (0.12F + 0.76F * along);
        float atY = y + height * (0.8F - 0.55F * Mth.sin(along * Mth.PI));
        int color = day ? 0xFFFFE9B0 : 0xFFD6E2FF;
        Glow.show(canvas, Glow.Shape.DISC, atX - big, atY - big, 2 * big, 2 * big, 0, color, color);
    }

    /** The same day, and so the same moon, at the hour that was chosen. */
    public long ticks(long world) {
        return Math.floorDiv(world, DAY) * DAY + Math.floorMod((hour.value() - FIRST) * HOUR, DAY);
    }
}
