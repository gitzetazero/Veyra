// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** The game's text box, with VEYRA's look. */
final class SearchBox extends EditBox {
    private static final int BLINK = 530;

    private final Label typed = new Label(Type.TEXT);
    private final Label before = new Label(Type.TEXT);
    private final Label hint;
    private final Motion busy = new Motion(160, false);
    private int left;
    private int top;
    private int wide;
    private int high;

    SearchBox(Component name, Consumer<String> changed) {
        super(Minecraft.getInstance().font, name);
        hint = new Label(Type.TEXT, name.getString());
        setBordered(false);
        setResponder(changed);
    }

    void hint(Component name) {
        hint.set(name.getString());
        setMessage(name);
    }

    void put(int newLeft, int newTop, int newWide, int newHigh) {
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
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade(ModulesScreen.fade(Minecraft.getInstance().gui.screen()));
        busy.go(isFocused() || isHovered());
        canvas.round(left, top, wide, high, 7, Colors.mix(Colors.LINE, Colors.OFF, busy.smooth()));
        canvas.round(left + 1, top + 1, wide - 2, high - 2, 7, Colors.ROW);
        int middle = top + high / 2;
        canvas.icon(Icon.SEARCH, left + canvas.px(10), middle - canvas.px(18) / 2, Colors.MUTED);
        int text = left + canvas.px(36);
        int room = wide - canvas.px(44);
        String value = getValue();
        if (value.isEmpty()) {
            hint.limit(room);
            canvas.text(hint, text, middle, Colors.FAINT);
        } else {
            typed.limit(room);
            typed.set(value);
            canvas.text(typed, text, middle, Colors.TEXT);
        }
        if (isFocused() && Util.getMillis() / BLINK % 2 == 0) {
            before.set(value.substring(0, getCursorPosition()));
            int at = value.isEmpty() ? 0 : Math.min(room, before.width(canvas.unit()));
            canvas.rect(text + at, middle - canvas.px(8), Math.max(1, canvas.px(1)), canvas.px(16), Colors.TEXT);
        }
        canvas.end();
        if (canConsumeInput()) {
            Minecraft.getInstance()
                    .textInputManager()
                    .setTextInputArea(getX(), getY(), getX() + getWidth(), getY() + getHeight());
        }
    }
}
