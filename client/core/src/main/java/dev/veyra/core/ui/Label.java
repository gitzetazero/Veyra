// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import dev.veyra.core.VeyraClient;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** A line of text that is only measured again when it changes. */
public final class Label {
    /** Height of the game's own letters, without their tails. */
    private static final int GAME_CAPITALS = 7;

    private static final int LAST_LATIN = 0x24F;

    private final Type type;
    private String text;
    private FormattedCharSequence line = FormattedCharSequence.EMPTY;
    private float unit;
    private int width;
    private int limit = Integer.MAX_VALUE;
    /** For languages that VEYRA's font does not have: how much larger the game's font is drawn, or 0. */
    private int larger;

    public Label(Type type, String text) {
        this.type = type;
        this.text = text;
    }

    public Label(Type type) {
        this(type, "");
    }

    public void set(String next) {
        if (!next.equals(text)) {
            text = next;
            unit = 0;
        }
    }

    /** The most that it can take, in pixels. What does not fit is cut. */
    public void limit(int pixels) {
        if (pixels != limit) {
            limit = pixels;
            unit = 0;
        }
    }

    /** Width in pixels of the screen. */
    public int width(float forUnit) {
        prepare(forUnit);
        return width;
    }

    FormattedCharSequence line() {
        return line;
    }

    int larger() {
        return larger;
    }

    /** How far the line under the letters is from the middle of the capitals. */
    int drop() {
        return Math.round(larger > 0 ? larger * GAME_CAPITALS / 2F : type.pixels(unit) * 0.35F);
    }

    private void prepare(float forUnit) {
        if (unit == forUnit) {
            return;
        }
        unit = forUnit;
        boolean own = text.codePoints().allMatch(Label::hasLetter);
        Style style =
                own ? Style.EMPTY.withFont(new FontDescription.Resource(VeyraClient.id(type.font(unit)))) : Style.EMPTY;
        larger = own ? 0 : Math.max(1, Math.round(type.pixels(unit) * 0.7F / GAME_CAPITALS));
        String shown = text;
        measure(shown, style);
        while (width > limit && shown.length() > 1) {
            shown = shown.substring(0, shown.length() - 1);
            measure(shown.stripTrailing() + "…", style);
        }
    }

    private void measure(String shown, Style style) {
        line = Component.literal(shown).setStyle(style).getVisualOrderText();
        width = Minecraft.getInstance().font.width(line) * Math.max(1, larger);
    }

    static boolean hasLetter(int letter) {
        return letter <= LAST_LATIN && letter >= ' ' || letter == '−' || letter == '…' || letter == '’';
    }
}
