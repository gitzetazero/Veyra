// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.modules.Module;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** A module with its switch. */
final class ModuleRow extends Press {
    private static final int COVER = 42;
    private static final int SIDE_SPACE = 12;
    private static final int KNOB = 16;

    private final Module module;
    private final Label name;
    private final Label about;
    private final Motion over = new Motion(120, false);
    private final Motion on;

    ModuleRow(Module module, Runnable action) {
        super(module.name(), action);
        this.module = module;
        name = new Label(Type.TITLE, module.name().getString());
        about = new Label(Type.NOTE, module.about().getString());
        on = new Motion(320, module.on());
    }

    @Override
    void draw(Canvas canvas) {
        over.go(isHovered());
        on.go(module.on());
        float hover = over.smooth();
        float color = on.smooth();
        if (hover > 0) {
            canvas.round(left, top, wide, high, 7, Colors.mix(Colors.RAISED & 0xFFFFFF, Colors.RAISED, hover));
        }
        int middle = top + high / 2;
        int x = left + canvas.px(SIDE_SPACE);
        int cover = canvas.px(COVER);
        int resting = Colors.mix(Colors.RAISED, Colors.EDGE, hover);
        canvas.round(x, middle - cover / 2, cover, cover, 7, Colors.mix(resting, Colors.TEXT, color));
        int inside = (cover - canvas.px(22)) / 2;
        canvas.icon(
                module.icon(),
                x + inside,
                middle - cover / 2 + inside,
                Colors.mix(Colors.MUTED, Colors.BACKGROUND, color));

        int text = x + cover + canvas.px(14);
        canvas.text(name, text, middle - canvas.px(9), Colors.TEXT);
        canvas.text(about, text, middle + canvas.px(11), Colors.MUTED);

        int track = canvas.px(40);
        int height = canvas.px(12) * 2;
        int right = left + wide - canvas.px(SIDE_SPACE) - track;
        canvas.round(right, middle - height / 2, track, height, 12, Colors.mix(Colors.OFF, Colors.TEXT, color));
        int knob = canvas.px(KNOB / 2F) * 2;
        int edge = (height - knob) / 2;
        int way = Math.round((track - knob - 2 * edge) * on.spring());
        canvas.round(
                right + edge + way,
                middle - knob / 2,
                knob,
                knob,
                KNOB / 2,
                Colors.mix(Colors.KNOB, Colors.BACKGROUND, color));
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        Component state = module.on() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
        return Component.empty()
                .append(module.name())
                .append(": ")
                .append(state)
                .append(". ")
                .append(module.about());
    }
}
