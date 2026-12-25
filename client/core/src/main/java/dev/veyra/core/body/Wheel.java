// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.menu.Person;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Every dance around the player, who is already doing the one that the mouse points to. */
final class Wheel extends Screen {
    private static final int FAR = 190;
    private static final int WIDE = 132;
    private static final int HIGH = 40;

    private final Emotes emotes;
    private final Motion open = new Motion(200, false);
    private final List<Label> names = new ArrayList<>();
    private final List<Motion> lit = new ArrayList<>();
    private int over = -1;

    Wheel(Emotes emotes) {
        super(Component.translatable("veyra.module.emotes"));
        this.emotes = emotes;
        for (Emote emote : Emote.values()) {
            names.add(new Label(Type.TEXT, emote.title().getString()));
            lit.add(new Motion(140, false));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        open.go(true);
        int dim = Math.round((Colors.DIM >>> 24) * open.smooth()) << 24 | Colors.DIM & 0xFFFFFF;
        graphics.fill(0, 0, width, height, dim);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Canvas canvas = Canvas.begin(graphics);
        float seen = open.smooth();
        canvas.fade(seen);
        int scale = minecraft.getWindow().getGuiScale();
        int middleX = minecraft.getWindow().getWidth() / 2;
        int middleY = minecraft.getWindow().getHeight() / 2;
        float dx = (float) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) * scale - middleX;
        float dy = (float) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) * scale - middleY;
        int count = names.size();
        float far = canvas.px(FAR) * (0.86F + 0.14F * seen);
        over = dx * dx + dy * dy < Mth.square(canvas.px(60))
                ? -1
                : Math.floorMod(Math.round((float) (Mth.atan2(dy, dx) / Mth.TWO_PI + 0.25) * count), count);
        if (over >= 0) {
            emotes.show(Emote.values()[over]);
        }
        int tall = canvas.px(230);
        Person.live(canvas, middleX - tall / 2, middleY - tall / 2, tall, tall, 0.72F, 0, emotes);
        for (int i = 0; i < count; i++) {
            float turn = Mth.TWO_PI * i / count - Mth.HALF_PI;
            int wide = canvas.px(WIDE);
            int high = canvas.px(HIGH);
            int x = middleX + Math.round(Mth.cos(turn) * far * 1.28F) - wide / 2;
            int y = middleY + Math.round(Mth.sin(turn) * far) - high / 2;
            Motion one = lit.get(i);
            one.go(i == over);
            float light = one.smooth();
            canvas.round(x, y, wide, high, 10, Colors.mix(Colors.BACKGROUND, Colors.TEXT, light));
            canvas.ring(x, y, wide, high, 10, Colors.mix(Colors.EDGE, Colors.TEXT, light));
            Label name = names.get(i);
            canvas.text(
                    name,
                    x + (wide - name.width(canvas.unit())) / 2,
                    y + high / 2,
                    Colors.mix(Colors.TEXT, Colors.BACKGROUND, light));
        }
        canvas.end();
    }

    private void choose() {
        onClose();
        if (over >= 0) {
            emotes.start(Emote.values()[over]);
        }
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (VeyraClient.EMOTES.matches(event)) {
            choose();
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            choose();
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
