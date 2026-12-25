// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Option;
import dev.veyra.core.option.Picture;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Something that the player can choose about a module. The right button puts it back as it was. */
abstract sealed class OptionRow<T extends Option> extends Press {
    /** Height of its name, for the ones that have it above. */
    private static final int NAME = 26;

    private static final int CHIP = 32;
    private static final int GAP = 6;

    final T option;
    final Label name;

    private OptionRow(T option) {
        super(option.name(), () -> {});
        this.option = option;
        name = new Label(Type.TEXT, option.name().getString());
    }

    static OptionRow<?> of(Option option) {
        return switch (option) {
            case Level level -> new Slide(level);
            case Choice choice -> new Chips(choice);
            case Toggle toggle -> new Check(toggle);
            case Tint tint -> new Swatches(tint);
            case Picture picture -> new Drop(picture);
        };
    }

    /** Height in units, which may change. */
    abstract int tall();

    /** What it is now, in words. */
    abstract Component now();

    /** Something was pressed at this pixel, or the mouse has moved to it without letting go. */
    abstract void at(int x, int y, boolean first);

    /** An arrow of the keyboard. */
    abstract void step(int way);

    final int px(float units) {
        return Math.round(units * ModulesScreen.unit());
    }

    private static int scale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public final boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && isMouseOver(event.x(), event.y())) {
            option.reset();
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public final void onClick(MouseButtonEvent event, boolean twice) {
        at((int) (event.x() * scale()), (int) (event.y() * scale()), true);
    }

    @Override
    protected final void onDrag(MouseButtonEvent event, double dx, double dy) {
        at((int) (event.x() * scale()), (int) (event.y() * scale()), false);
    }

    @Override
    public final void onPress(InputWithModifiers input) {
        step(1);
    }

    @Override
    public final boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_LEFT -> step(-1);
            case InputConstants.KEY_RIGHT -> step(1);
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    protected final MutableComponent createNarrationMessage() {
        return Component.empty().append(option.name()).append(": ").append(now());
    }

    private static final class Slide extends OptionRow<Level> {
        private static final int KNOB = 16;

        private final Label value = new Label(Type.DETAIL);
        private final Motion over = new Motion(120, false);

        Slide(Level option) {
            super(option);
        }

        @Override
        int tall() {
            return 50;
        }

        @Override
        Component now() {
            return Component.literal(option.text());
        }

        @Override
        void at(int x, int y, boolean first) {
            int knob = px(KNOB);
            option.place((float) (x - left - knob / 2) / (wide - knob));
        }

        @Override
        void step(int way) {
            option.move(way);
        }

        @Override
        void draw(Canvas canvas) {
            over.go(isHovered());
            int line = top + canvas.px(13);
            value.set(option.text());
            canvas.text(name, left, line, Colors.TEXT);
            canvas.text(value, left + wide - value.width(canvas.unit()), line, Colors.MUTED);
            int knob = canvas.px(KNOB / 2F) * 2;
            int middle = top + canvas.px(36);
            int thick = canvas.px(2) * 2;
            int way = Math.round((wide - knob) * option.place());
            canvas.round(left, middle - thick / 2, wide, thick, 2, Colors.OFF);
            canvas.round(left, middle - thick / 2, way + knob / 2, thick, 2, Colors.TEXT);
            int color = Colors.mix(Colors.TEXT, 0xFFFFFFFF, over.smooth());
            canvas.round(left + way, middle - knob / 2, knob, knob, KNOB / 2, color);
        }
    }

    private static final class Chips extends OptionRow<Choice> {
        private final List<Label> names = new ArrayList<>();
        private final List<Motion> on = new ArrayList<>();

        Chips(Choice option) {
            super(option);
            for (int i = 0; i < option.size(); i++) {
                names.add(new Label(Type.TEXT, option.name(i).getString()));
                on.add(new Motion(200, i == option.index()));
            }
        }

        /** Three in a row, or two when there are two or four. */
        private int across() {
            return option.size() % 3 == 0 || option.size() > 4 ? 3 : 2;
        }

        @Override
        int tall() {
            return NAME + Math.ceilDiv(option.size(), across()) * (CHIP + GAP) + 4;
        }

        @Override
        Component now() {
            return option.name(option.index());
        }

        @Override
        void at(int x, int y, boolean first) {
            int row = Math.floorDiv(y - top - px(NAME), px(CHIP + GAP));
            int column = Math.clamp((long) (x - left) * across() / Math.max(1, wide), 0, across() - 1);
            int which = row * across() + column;
            if (row >= 0 && which < option.size()) {
                option.choose(which);
            }
        }

        @Override
        void step(int way) {
            option.choose(Math.floorMod(option.index() + way, option.size()));
        }

        @Override
        void draw(Canvas canvas) {
            canvas.text(name, left, top + canvas.px(13), Colors.TEXT);
            int gap = canvas.px(GAP);
            int each = (wide - (across() - 1) * gap) / across();
            int tall = canvas.px(CHIP);
            for (int i = 0; i < names.size(); i++) {
                int x = left + i % across() * (each + gap);
                int y = top + canvas.px(NAME) + i / across() * (tall + gap);
                Motion chosen = on.get(i);
                chosen.go(i == option.index());
                float lit = chosen.smooth();
                Label label = names.get(i);
                label.limit(each - canvas.px(8));
                canvas.round(x, y, each, tall, 7, Colors.mix(Colors.RAISED, Colors.TEXT, lit));
                int color = Colors.mix(Colors.MUTED, Colors.BACKGROUND, lit);
                canvas.text(label, x + (each - label.width(canvas.unit())) / 2, y + tall / 2, color);
            }
        }
    }

    /** A place where the player lets go of an image. Pressing it opens the folder where it is kept. */
    private static final class Drop extends OptionRow<Picture> {
        private static final int PLACE = 58;

        private final Label line = new Label(Type.DETAIL);
        private final Motion over = new Motion(120, false);
        private int seen = -1;
        private boolean has;

        Drop(Picture option) {
            super(option);
        }

        @Override
        int tall() {
            return NAME + PLACE + 4;
        }

        @Override
        Component now() {
            return Component.translatable(option.has() ? "veyra.picture.has" : "veyra.picture.none");
        }

        @Override
        void at(int x, int y, boolean first) {
            if (first && has) {
                option.reset();
            }
        }

        @Override
        void step(int way) {
            at(0, 0, true);
        }

        @Override
        void draw(Canvas canvas) {
            if (seen != option.version()) {
                seen = option.version();
                has = option.has();
            }
            over.go(isHovered());
            canvas.text(name, left, top + canvas.px(13), Colors.TEXT);
            int y = top + canvas.px(NAME);
            int tall = canvas.px(PLACE);
            float light = over.smooth();
            canvas.round(left, y, wide, tall, 7, Colors.ROW);
            canvas.ring(left, y, wide, tall, 7, Colors.mix(Colors.EDGE, Colors.OFF, light));
            int side = canvas.px(18);
            canvas.icon(
                    has ? Icon.CHECK : Icon.IMAGE,
                    left + (wide - side) / 2,
                    y + canvas.px(11),
                    Colors.mix(Colors.MUTED, Colors.TEXT, has ? 1 : light));
            line.set(Component.translatable(
                            has ? isHovered() ? "veyra.picture.away" : "veyra.picture.has" : "veyra.picture.none")
                    .getString());
            line.limit(wide - canvas.px(16));
            canvas.text(line, left + (wide - line.width(canvas.unit())) / 2, y + canvas.px(42), Colors.MUTED);
        }
    }

    private static final class Check extends OptionRow<Toggle> {
        private final Knob knob;

        Check(Toggle option) {
            super(option);
            knob = new Knob(option.name(), option::on, () -> {});
        }

        @Override
        int tall() {
            return 40;
        }

        @Override
        Component now() {
            return option.on()
                    ? net.minecraft.network.chat.CommonComponents.OPTION_ON
                    : net.minecraft.network.chat.CommonComponents.OPTION_OFF;
        }

        @Override
        void at(int x, int y, boolean first) {
            if (first) {
                option.turn();
            }
        }

        @Override
        void step(int way) {
            option.turn();
        }

        @Override
        void draw(Canvas canvas) {
            canvas.text(name, left, top + high / 2, Colors.TEXT);
            knob.put(left + wide - canvas.px(Knob.WIDE), top, canvas.px(Knob.WIDE), high);
            knob.draw(canvas);
        }
    }

    private static final class Swatches extends OptionRow<Tint> {
        private static final int ACROSS = 6;
        private static final int HUES = 24;
        private static final int BAR = 30;

        private final List<Motion> on = new ArrayList<>();
        /** Whether the mouse was pressed on the bar with every colour. */
        private boolean turning;

        Swatches(Tint option) {
            super(option);
            for (int i = 0; i < Tint.COUNT; i++) {
                on.add(new Motion(200, i == option.index()));
            }
        }

        private static int rows() {
            return Math.ceilDiv(Tint.COUNT, ACROSS);
        }

        @Override
        int tall() {
            return NAME + rows() * (CHIP + GAP) + (option.index() == Tint.OWN ? BAR : 0) + 4;
        }

        @Override
        Component now() {
            int which = option.index();
            String id =
                    which < Tint.PAIRS.size() ? Tint.PAIRS.get(which).id() : which == Tint.RAINBOW ? "rainbow" : "own";
            return Component.translatable("veyra.color." + id);
        }

        @Override
        void at(int x, int y, boolean first) {
            int row = Math.floorDiv(y - top - px(NAME), px(CHIP + GAP));
            if (first) {
                turning = option.index() == Tint.OWN && row >= rows();
            }
            if (turning) {
                option.hue((float) (x - left) / wide);
            } else if (row >= 0 && row < rows()) {
                int column = Math.clamp((long) (x - left) * ACROSS / Math.max(1, wide), 0, ACROSS - 1);
                if (row * ACROSS + column < Tint.COUNT) {
                    option.choose(row * ACROSS + column);
                }
            }
        }

        @Override
        void step(int way) {
            option.choose(Math.floorMod(option.index() + way, Tint.COUNT));
        }

        @Override
        void draw(Canvas canvas) {
            canvas.text(name, left, top + canvas.px(13), Colors.TEXT);
            int gap = canvas.px(GAP);
            int each = (wide - (ACROSS - 1) * gap) / ACROSS;
            int tall = canvas.px(CHIP);
            for (int i = 0; i < Tint.COUNT; i++) {
                int x = left + i % ACROSS * (each + gap);
                int y = top + canvas.px(NAME) + i / ACROSS * (tall + gap);
                Motion chosen = on.get(i);
                chosen.go(i == option.index());
                int one = option.at(i, 0);
                int two = option.at(i, 1);
                int edge = Math.round(canvas.px(2) * chosen.smooth());
                if (edge > 0) {
                    canvas.round(x, y, each, tall, 7, Colors.TEXT);
                    canvas.round(
                            x + edge,
                            y + edge,
                            each - 2 * edge,
                            tall - 2 * edge,
                            edge == canvas.px(2) ? 5 : 7,
                            Colors.BACKGROUND);
                }
                int in = 2 * edge;
                canvas.round(x + in, y + in, each - 2 * in, tall - 2 * in, 7, one, two);
            }
            if (option.index() == Tint.OWN) {
                bar(canvas, top + canvas.px(NAME) + rows() * (tall + gap) + canvas.px(8));
            }
        }

        private void bar(Canvas canvas, int y) {
            int tall = canvas.px(12);
            for (int i = 0; i < HUES; i++) {
                int from = left + wide * i / HUES;
                int to = left + wide * (i + 1) / HUES;
                canvas.rect(from, y, to - from, tall, Tint.wheel((i + 0.5F) / HUES, 0.62F));
            }
            int mark = canvas.px(4);
            int x = left + Math.round(option.hue() * (wide - mark));
            canvas.rect(x - 1, y - canvas.px(3), mark + 2, tall + canvas.px(6), Colors.BACKGROUND);
            canvas.rect(x, y - canvas.px(2), mark, tall + canvas.px(4), 0xFFFFFFFF);
        }
    }
}
