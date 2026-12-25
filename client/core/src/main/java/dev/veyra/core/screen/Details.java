// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Option;
import dev.veyra.core.option.Picture;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The column with everything that can be changed about a module, and how it looks. */
final class Details {
    static final int WIDE = 292;
    private static final int SPACE = 18;
    private static final int TITLE = 60;
    private static final int PICTURE = 144;
    private static final int GAP = 10;

    final Module module;
    final IconPress reset;
    final Knob knob;
    final List<OptionRow<?>> rows = new ArrayList<>();
    private final Label name;
    private final Label about;
    private int left;
    private int top;
    private int high;
    private int scroll;

    Details(Module module) {
        this.module = module;
        name = new Label(Type.VALUE, module.name().getString());
        about = new Label(Type.NOTE, module.about().getString());
        reset = new IconPress(
                Icon.RESET,
                16,
                Component.translatable("veyra.modules.reset"),
                () -> module.options().stream()
                        .filter(option -> !(option instanceof Picture))
                        .forEach(Option::reset));
        reset.setVisible(!module.options().isEmpty());
        knob = new Knob(
                Component.translatable("veyra.modules.turn", module.name()),
                module::on,
                () -> Modules.turn(module, !module.on()));
        module.options().forEach(option -> rows.add(OptionRow.of(option)));
    }

    void put(int newLeft, int newTop, int newHigh, float unit) {
        left = newLeft;
        top = newTop;
        high = newHigh;
        int space = Math.round(SPACE * unit);
        int inside = Math.round(WIDE * unit) - 2 * space;
        int button = Math.round(32 * unit);
        int titleRight = left + Math.round((WIDE - 50) * unit);
        reset.put(titleRight - button, top + Math.round(14 * unit), button, button);
        name.limit(titleRight - button - left - space - Math.round(4 * unit));
        about.limit(inside - Math.round((Knob.WIDE + 12) * unit));

        int first = top + Math.round((TITLE + PICTURE) * unit);
        knob.put(
                left + space + inside - Math.round(Knob.WIDE * unit),
                first + Math.round(6 * unit),
                Math.round(Knob.WIDE * unit),
                Math.round(40 * unit));
        int y = first + Math.round(58 * unit);
        int list = y;
        for (OptionRow<?> row : rows) {
            int tall = Math.round(row.tall() * unit);
            row.put(left + space, y - scroll, inside, tall);
            row.between(list, top + high);
            y += tall + Math.round(GAP * unit);
        }
        scroll = Math.clamp(scroll, 0, Math.max(0, y - top - high));
    }

    /** A new image is there to be seen, so the style that shows it is chosen. */
    void uses() {
        for (Option option : module.options()) {
            if (option instanceof Choice choice) {
                choice.own();
            }
        }
        if (!module.on()) {
            Modules.turn(module, true);
        }
    }

    void scroll(int pixels) {
        scroll += pixels;
    }

    void draw(GuiGraphicsExtractor graphics, float fade) {
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade(fade);
        int space = canvas.px(SPACE);
        int inside = canvas.px(WIDE) - 2 * space;
        canvas.rect(left, top + 1, 1, high - 2, Colors.LINE);
        canvas.text(name, left + space, top + canvas.px(TITLE) / 2, Colors.TEXT);
        int y = top + canvas.px(TITLE);
        int tall = canvas.px(PICTURE);
        canvas.rect(left + space, y, inside, tall, 0xFF10151C, 0xFF1A222C);
        canvas.only(left + space, y, inside, tall);
        module.preview(canvas, left + space, y, inside, tall);
        canvas.anywhere();
        canvas.fade(fade);
        canvas.notches(left + space, y, inside, tall, Colors.BACKGROUND);
        canvas.text(about, left + space, y + tall + canvas.px(26), Colors.MUTED);
        canvas.end();
        if (reset.isVisible()) {
            reset.extractRenderState(graphics);
        }
        knob.extractRenderState(graphics);
        int list = y + tall + Math.round(54 * ModulesScreen.unit());
        canvas = Canvas.begin(graphics);
        canvas.only(left, list, canvas.px(WIDE), top + high - list - 1);
        canvas.end();
        rows.forEach(row -> row.extractRenderState(graphics));
        graphics.disableScissor();
    }
}
