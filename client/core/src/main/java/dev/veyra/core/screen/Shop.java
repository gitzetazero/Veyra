// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Preset;
import dev.veyra.core.modules.Presets;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import dev.veyra.core.visual.Glow;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** Every preset with its pictures, and one of them seen from near once it is pressed. */
final class Shop {
    private static final int GAP = 12;
    private static final int SPACE = 18;
    private static final int FOOT = 118;
    private static final int THUMB = 76;

    /** How long each picture stays, and how long it takes to become the next. */
    private static final int STAY = 5200;

    private static final int CHANGE = 700;

    private final Photos photos = new Photos();
    private final List<PresetCard> cards = new ArrayList<>();
    private final List<Thumb> thumbs = new ArrayList<>();
    private final IconPress back;
    private final UsePress use;
    private final TextPress mine;
    private final Motion here = new Motion(240, false);
    private final Motion near = new Motion(340, false);
    private final Motion canGo = new Motion(300, false);
    private final Label name = new Label(Type.VALUE);
    private final Label about = new Label(Type.TEXT);
    /** The one that is seen from near, also while it goes away. */
    private @Nullable PresetCard chosen;

    private int which;
    private int previous;
    private long since;
    private int left;
    private int top;
    private int wide;
    private int high;

    /** `add` puts each thing that can be pressed in the screen. */
    Shop(Consumer<Press> add) {
        back = new IconPress(Icon.BACK, 18, Component.translatable("gui.back"), true, this::leave);
        use = new UsePress();
        mine = new TextPress(Icon.RESET, Component.translatable("veyra.presets.back"), false, () -> {
            Presets.back();
            check();
        });
        add.accept(back);
        add.accept(use);
        add.accept(mine);
        for (int i = 0; i < Photos.COUNT; i++) {
            Thumb thumb = new Thumb(i);
            thumbs.add(thumb);
            add.accept(thumb);
        }
        for (Preset preset : Presets.all()) {
            PresetCard[] own = new PresetCard[1];
            own[0] = new PresetCard(preset, photos, () -> open(own[0]));
            cards.add(own[0]);
            add.accept(own[0]);
        }
    }

    void check() {
        cards.forEach(PresetCard::check);
    }

    private void open(PresetCard card) {
        chosen = card;
        name.set(card.preset.name().getString());
        about.set(card.preset.about().getString());
        near.go(true);
        which = 0;
        previous = 0;
        since = Util.getMillis();
    }

    /** Back to the list. */
    void leave() {
        near.go(false);
    }

    /** Whether one of them is seen from near. */
    boolean isNear() {
        return near.on() && here.on();
    }

    /** The one that is seen from near. */
    @Nullable
    String near() {
        return isNear() && chosen != null ? chosen.preset.id() : null;
    }

    void open(String id) {
        cards.stream().filter(card -> card.preset.id().equals(id)).findFirst().ifPresent(this::open);
    }

    private void turn(int next) {
        if (next != which) {
            previous = which;
            which = next;
        }
        since = Util.getMillis();
    }

    /**
     * Puts everything where it has to be now.
     *
     * @return how high the list is, in pixels
     */
    int arrange(
            boolean open,
            Predicate<Preset> fits,
            int newLeft,
            int newTop,
            int newWide,
            int newHigh,
            int scroll,
            float unit) {
        here.go(open);
        left = newLeft;
        top = newTop;
        wide = newWide;
        high = newHigh;
        float seen = here.smooth();
        float close = near.smooth();
        if (chosen != null && !near.on() && close == 0) {
            chosen = null;
        }
        int space = Math.round(SPACE * unit);
        int gap = Math.round(GAP * unit);
        int room = wide - 2 * space;
        int across = room >= 520 * unit ? 2 : 1;
        int each = (room - (across - 1) * gap) / across;
        int tall = PresetCard.tall(each, unit);
        int count = 0;
        for (PresetCard card : cards) {
            boolean shown = open && fits.test(card.preset);
            if (shown) {
                card.put(
                        left + space + count % across * (each + gap),
                        top - scroll + count / across * (tall + gap),
                        each,
                        tall);
                count++;
            }
            card.appear(shown, seen * (1 - close));
            card.between(top, top + high);
        }
        int foot = top + high - Math.round(FOOT * unit);
        boolean pressed = open && near.on();
        float all = seen * close;
        int button = Math.round(34 * unit);
        back.show(pressed, all);
        back.put(left + space + Math.round(10 * unit), top + Math.round(10 * unit), button, button);
        int height = Math.round(38 * unit);
        int width = Math.round(136 * unit);
        int right = left + wide - space;
        use.show(pressed, all);
        use.put(right - width, foot + Math.round(20 * unit), width, height);
        int wider = mine.width(unit) + Math.round(20 * unit);
        mine.show(pressed && Presets.canGoBack(), all * canGo.smooth());
        canGo.go(Presets.canGoBack());
        mine.put(right - width - wider - Math.round(6 * unit), foot + Math.round(20 * unit), wider, height);
        int small = Math.round(THUMB * unit);
        int low = Math.round(small * 9F / 16);
        for (int i = 0; i < thumbs.size(); i++) {
            Thumb thumb = thumbs.get(i);
            thumb.show(pressed, all);
            int far = thumbs.size() - i;
            thumb.put(
                    right - Math.round(10 * unit) - far * small - (far - 1) * Math.round(6 * unit),
                    foot - Math.round(10 * unit) - low,
                    small,
                    low);
        }
        return count == 0 ? 0 : Math.ceilDiv(count, across) * (tall + gap) - gap + space;
    }

    void draw(GuiGraphicsExtractor graphics, float fade) {
        for (PresetCard card : cards) {
            if (card.isVisible() && card.top + card.high > top && card.top < top + high) {
                card.extractRenderState(graphics);
            }
        }
        if (chosen != null && here.smooth() > 0) {
            Canvas canvas = Canvas.begin(graphics);
            canvas.fade(fade * here.smooth());
            large(canvas, chosen, fade * here.smooth());
            canvas.end();
            thumbs.forEach(thumb -> thumb.extractRenderState(graphics));
            back.extractRenderState(graphics);
            use.extractRenderState(graphics);
            mine.extractRenderState(graphics);
        }
    }

    /** The picture grows from its place in the list to fill the window. */
    private void large(Canvas canvas, PresetCard card, float seen) {
        float close = near.smooth();
        int space = canvas.px(SPACE);
        int inner = canvas.px(PresetCard.SPACE);
        int foot = top + high - canvas.px(FOOT);
        int x = between(card.left + inner, left + space, close);
        int y = between(card.top + inner, top, close);
        int width = between(card.wide - 2 * inner, wide - 2 * space, close);
        int height = between(Math.round((card.wide - 2 * inner) * 9F / 16), foot - top, close);
        long now = Util.getMillis();
        if (now - since > STAY) {
            turn((which + 1) % Photos.COUNT);
        }
        float moved = previous == which ? 1 : Motion.ease((float) (now - since) / CHANGE);
        canvas.rect(x, y, width, height, Colors.RAISED);
        // While it grows it is the same picture as in the card, that is already there.
        if (moved < 1) {
            photos.draw(canvas, card.preset, previous, x, y, width, height, 1.05F, 1);
        }
        photos.draw(
                canvas,
                card.preset,
                which,
                x,
                y,
                width,
                height,
                1 + 0.05F * Math.min(1, (float) (now - since) / STAY),
                moved);
        canvas.fade(seen * close);
        int shade = canvas.px(90);
        canvas.rect(x, y + height - shade, width, shade, 0x000C0D0F, 0x800C0D0F);
        canvas.fade(seen);
        canvas.notches(x, y, width, height, Colors.BACKGROUND);
        canvas.fade(seen * close);
        int rise = Math.round((1 - close) * canvas.px(14));
        int text = left + space;
        canvas.text(name, text, foot + canvas.px(28) + rise, Colors.TEXT);
        about.limit(wide - 2 * space);
        canvas.text(about, text, foot + canvas.px(52) + rise, Colors.MUTED);
        // What it is made of.
        int at = text;
        int step = canvas.px(28);
        int middle = foot + canvas.px(88) + rise;
        int count = card.preset.modules().size();
        int i = 0;
        for (Module module : card.preset.modules().keySet()) {
            canvas.icon(
                    module.icon(),
                    at,
                    middle - canvas.px(11),
                    Colors.mix(card.tint.at(0), card.tint.at(1), (float) i / Math.max(1, count - 1)));
            at += step;
            i++;
        }
    }

    private static int between(int from, int to, float part) {
        return Math.round(from + (to - from) * part);
    }

    void close() {
        photos.close();
    }

    /** One of the pictures, small, to go to it. */
    private final class Thumb extends Press {
        private final int number;
        private final Motion over = new Motion(140, false);
        private final Motion now = new Motion(300, false);

        Thumb(int number) {
            super(Component.translatable("veyra.presets.photo", number + 1), () -> turn(number));
            this.number = number;
        }

        @Override
        void draw(Canvas canvas) {
            if (chosen == null) {
                return;
            }
            over.go(isHovered());
            now.go(which == number);
            float lit = Math.max(0.6F * over.smooth(), now.smooth());
            int edge = canvas.px(1) + 1;
            canvas.rect(
                    left - edge, top - edge, wide + 2 * edge, high + 2 * edge, Colors.mix(0x66FFFFFF, 0xFFFFFFFF, lit));
            photos.draw(canvas, chosen.preset, number, left, top, wide, high, 1, 1);
        }
    }

    /** The button that changes everything at once. It has the colours of what it brings. */
    private final class UsePress extends Press {
        private final Label word = new Label(
                Type.TITLE, Component.translatable("veyra.presets.use").getString());
        private final Label done = new Label(
                Type.TITLE, Component.translatable("veyra.presets.used").getString());
        private final Motion over = new Motion(140, false);
        private final Motion used = new Motion(380, false);

        UsePress() {
            super(Component.translatable("veyra.presets.use"), () -> {
                if (chosen != null) {
                    Presets.use(chosen.preset);
                    check();
                }
            });
        }

        @Override
        void draw(Canvas canvas) {
            if (chosen == null) {
                return;
            }
            over.go(isHovered());
            used.go(chosen.used());
            float is = used.smooth();
            Tint tint = chosen.tint;
            float light = 0.25F * over.smooth();
            int one = Colors.mix(tint.at(0), 0xFFFFFFFF, light);
            int two = Colors.mix(tint.at(1), 0xFFFFFFFF, light);
            canvas.round(left, top, wide, high, 7, one, two);
            int edge = Math.max(1, canvas.px(1));
            if (is > 0) {
                canvas.round(
                        left + edge, top + edge, wide - 2 * edge, high - 2 * edge, 7, Glow.fade(Colors.BACKGROUND, is));
            }
            int middle = top + high / 2;
            int color = Colors.mix(Colors.BACKGROUND, one, is);
            int icon = canvas.px(18);
            int width = done.width(canvas.unit()) + icon + canvas.px(8);
            if (used.on()) {
                canvas.icon(Icon.CHECK, left + (wide - width) / 2, middle - icon / 2, color);
                canvas.text(done, left + (wide + width) / 2 - done.width(canvas.unit()), middle, color);
            } else {
                canvas.text(word, left + (wide - word.width(canvas.unit())) / 2, middle, color);
            }
        }
    }
}
