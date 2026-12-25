// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** Something that can be pressed. It is placed in pixels of the screen, like everything that VEYRA draws. */
abstract class Press extends AbstractButton {
    private final Runnable action;
    int left;
    int top;
    int wide;
    int high;

    Press(Component name, Runnable action) {
        super(0, 0, 0, 0, name);
        this.action = action;
    }

    final void put(int newLeft, int newTop, int newWide, int newHigh) {
        left = newLeft;
        top = newTop;
        wide = newWide;
        high = newHigh;
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        setX(Math.floorDiv(left, scale));
        setY(Math.floorDiv(top, scale));
        setWidth(Math.ceilDiv(wide, scale));
        setHeight(Math.ceilDiv(high, scale));
    }

    @Override
    public void onPress(InputWithModifiers input) {
        action.run();
    }

    @Override
    protected final void extractContents(GuiGraphicsExtractor graphics) {
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade(ModulesScreen.fade(Minecraft.getInstance().gui.screen()));
        if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
            int edge = canvas.px(2);
            canvas.round(left, top, wide, high, 7, Colors.TEXT);
            canvas.round(left + edge, top + edge, wide - 2 * edge, high - 2 * edge, 7, Colors.BACKGROUND);
        }
        draw(canvas);
        canvas.end();
    }

    abstract void draw(Canvas canvas);

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
