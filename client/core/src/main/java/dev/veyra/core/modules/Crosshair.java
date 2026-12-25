// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.mojang.blaze3d.platform.Window;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.GameType;

/** The player's own crosshair instead of the game's. */
public final class Crosshair extends Module {
    private static final int EDGE = 0xB0000000;
    private static final int WHITE = 8;

    private final Choice shape = has(new Choice("crosshair", "cross", "gap", "dot", "tee"));
    private final Tint tint = has(new Tint(WHITE));
    private final Level size = has(new Level("size", 7, 2, 20, 1, " px"));
    private final Level thick = has(new Level("thickness", 2, 1, 6, 1, " px"));
    private final Toggle edge = has(new Toggle("edge", true));

    Crosshair() {
        super("crosshair", Icon.CROSSHAIR, Category.COMBAT);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        canvas.rect(x, y, width, height, 0xFF7FA9D8, 0xFF5E8A4C);
        shape(canvas, x + width / 2, y + height / 2);
    }

    void draw(Minecraft client, LocalPlayer player, Canvas canvas) {
        if (!client.options.getCameraType().isFirstPerson()
                || client.gameMode == null
                || client.gameMode.getPlayerMode() == GameType.SPECTATOR) {
            return;
        }
        Window window = client.getWindow();
        int x = window.getWidth() / 2;
        int y = window.getHeight() / 2;
        shape(canvas, x, y);
        float ready = player.getAttackStrengthScale(0);
        if (ready < 1 && client.options.attackIndicator().get() == AttackIndicatorStatus.CROSSHAIR) {
            int wide = canvas.px(26);
            int high = Math.max(2, canvas.px(3));
            int top = y + canvas.px(size.value() + 9);
            canvas.rect(x - wide / 2, top, wide, high, EDGE);
            canvas.rect(x - wide / 2, top, Math.round(wide * ready), high, tint.at(0));
        }
    }

    public void shape(Canvas canvas, int x, int y) {
        int wide = Math.max(1, canvas.px(thick.value()));
        int far = canvas.px(size.value());
        if (edge.on()) {
            lines(canvas, x, y, wide, far, Math.max(1, canvas.px(1)), EDGE);
        }
        lines(canvas, x, y, wide, far, 0, tint.at(0));
    }

    private void lines(Canvas canvas, int x, int y, int wide, int far, int out, int color) {
        int left = x - wide / 2;
        int top = y - wide / 2;
        if (shape.index() == 2) {
            piece(canvas, left - wide / 2, top - wide / 2, wide + 2 * (wide / 2), wide + 2 * (wide / 2), out, color);
            return;
        }
        int gap = shape.index() == 1 ? Math.max(2, far / 2) : 0;
        if (gap == 0) {
            if (shape.index() == 0) {
                // Two crossing pieces: the second one skips the middle, which is already painted.
                piece(canvas, left - far, top, wide + 2 * far, wide, out, color);
                piece(canvas, left, top - far, wide, far - out, out, color);
                piece(canvas, left, top + wide + out, wide, far - out, out, color);
            } else {
                piece(canvas, left - far, top, wide + 2 * far, wide, out, color);
                piece(canvas, left, top + wide + out, wide, far - out, out, color);
            }
            return;
        }
        piece(canvas, left - gap - far, top, far, wide, out, color);
        piece(canvas, left + wide + gap, top, far, wide, out, color);
        piece(canvas, left, top - gap - far, wide, far, out, color);
        piece(canvas, left, top + wide + gap, wide, far, out, color);
    }

    private static void piece(Canvas canvas, int x, int y, int width, int height, int out, int color) {
        if (width > 0 && height > 0) {
            canvas.rect(x - out, y - out, width + 2 * out, height + 2 * out, color);
        }
    }
}
