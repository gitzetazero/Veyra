// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.modules.Preset;
import dev.veyra.core.modules.Presets;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import net.minecraft.network.chat.Component;

/** A preset in the list: its picture, its name and what it is like. */
final class PresetCard extends Press {
    private static final int WORDS = 66;
    static final int SPACE = 7;

    final Preset preset;
    final Tint tint;
    private final Photos photos;
    private final Label name;
    private final Label about;
    private final Label used =
            new Label(Type.DETAIL, Component.translatable("veyra.presets.used").getString());
    private final Motion over = new Motion(160, false);
    private final Motion near = new Motion(700, false);
    private final Motion chosen;
    private final Motion shown = new Motion(260, false);
    private boolean wanted;
    private boolean uses;
    private float all = 1;

    PresetCard(Preset preset, Photos photos, Runnable action) {
        super(preset.name(), action);
        this.preset = preset;
        this.photos = photos;
        tint = preset.tint();
        name = new Label(Type.TITLE, preset.name().getString());
        about = new Label(Type.NOTE, preset.about().getString());
        uses = Presets.uses(preset);
        chosen = new Motion(260, uses);
    }

    /** How high it is when it is this wide. */
    static int tall(int width, float unit) {
        int space = Math.round(SPACE * unit);
        return Math.round((width - 2 * space) * 9F / 16) + space + Math.round(WORDS * unit);
    }

    boolean used() {
        return uses;
    }

    void check() {
        uses = Presets.uses(preset);
    }

    /** `list` is how much of the whole list is seen. */
    void appear(boolean here, float list) {
        wanted = here;
        shown.go(here);
        all = list;
        setVisible(shown.smooth() * all > 0);
        active = here && all > 0.5F;
    }

    @Override
    int radius() {
        return 10;
    }

    @Override
    float seen() {
        return shown.smooth() * all;
    }

    @Override
    void draw(Canvas canvas) {
        over.go(wanted && active && isHovered());
        near.go(wanted && active && isHovered());
        chosen.go(uses);
        float hover = over.smooth();
        float lit = chosen.smooth();
        int one = tint.at(0);
        int two = tint.at(1);
        int edge = Colors.mix(Colors.LINE, one, Math.max(0.75F * hover, lit));
        int last = Colors.mix(Colors.LINE, two, Math.max(0.75F * hover, lit));
        int body = Colors.mix(Colors.ROW, Colors.RAISED, hover);
        canvas.round(left, top, wide, high, 10, body);
        canvas.ring(left, top, wide, high, 10, edge, last);
        int space = canvas.px(SPACE);
        int across = wide - 2 * space;
        int tall = high - canvas.px(WORDS) - space;
        canvas.rect(left + space, top + space, across, tall, Colors.RAISED);
        photos.draw(canvas, preset, 0, left + space, top + space, across, tall, 1 + 0.05F * near.smooth(), 1);
        canvas.notches(left + space, top + space, across, tall, body);
        int text = left + canvas.px(14);
        int middle = top + space + tall + canvas.px(WORDS) / 2;
        name.limit(wide - canvas.px(28));
        about.limit(wide - canvas.px(28));
        canvas.text(name, text, middle - canvas.px(11), Colors.TEXT);
        canvas.text(about, text, middle + canvas.px(12), Colors.MUTED);
        if (lit > 0) {
            canvas.faint(lit);
            int width = used.width(canvas.unit()) + canvas.px(18 + 6 + 20);
            int height = canvas.px(28);
            int x = left + wide - width - canvas.px(16);
            int y = top + canvas.px(16);
            canvas.round(x, y, width, height, 7, one, two);
            canvas.icon(Icon.CHECK, x + canvas.px(8), y + (height - canvas.px(18)) / 2, Colors.BACKGROUND);
            canvas.text(used, x + canvas.px(8 + 18 + 6), y + height / 2, Colors.BACKGROUND);
        }
    }
}
