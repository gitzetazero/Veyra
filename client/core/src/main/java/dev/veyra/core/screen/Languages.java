// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.Tongue;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.FontOptionsScreen;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** All the languages of the game. The one that is pressed is used at once, here and in the launcher. */
public final class Languages extends Sheet {
    private static final int WIDTH = 640;
    private static final int HEIGHT = 560;
    private static final int FOOT = 52;
    private static final int ROW = 52;

    private final Label nothing = new Label(Type.TEXT);
    private final Label also = new Label(Type.NOTE);
    private final List<Row> rows = new ArrayList<>();
    private SearchBox search;
    private @Nullable TextPress letters;
    private String wanted = "";
    private boolean opened;

    public Languages(@Nullable Screen parent) {
        super(Component.translatable("veyra.language"), parent, WIDTH);
    }

    @Override
    void build() {
        rows.clear();
        search = addRenderableWidget(new SearchBox(Component.translatable("veyra.language.search"), this::find));
        search.setValue(wanted);
        Collator order = Collator.getInstance(Locale.ROOT);
        minecraft.getLanguageManager().getLanguages().entrySet().stream()
                .sorted(Comparator.comparing(language -> language.getValue().name(), order))
                .forEach(language -> rows.add(addListed(new Row(language.getKey(), language.getValue()))));
        letters = null;
        words();
    }

    /** The button with words is made again for each language. */
    private void words() {
        take(letters);
        letters = add(new TextPress(
                null,
                Component.translatable("options.font"),
                false,
                () -> minecraft.gui.setScreen(new FontOptionsScreen(this, minecraft.options))));
    }

    @Override
    int tall() {
        return HEIGHT;
    }

    @Override
    int foot() {
        return FOOT;
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    private void choose(String code) {
        Tongue.choose(code);
        words();
    }

    private void find(String text) {
        wanted = plain(text.trim());
        // What is found is there at once.
        scrollTo = 0;
        scroll = 0;
    }

    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    @Override
    void settle() {
        int across = px(210);
        search.put(left + wide - px(56) - across, top + px(13), across, px(34));
        int tall = px(34);
        int room = letters.width(unit) + px(24);
        letters.put(left + wide - px(8) - room, top + high - (px(FOOT) + tall) / 2, room, tall);
        also.limit(wide - room - px(SPACE + 20));
    }

    @Override
    int list(int x, int y, int across) {
        int gap = px(GAP);
        int each = (across - gap) / 2;
        int count = 0;
        for (Row row : rows) {
            boolean fits = row.words.contains(wanted);
            if (fits) {
                row.put(x + count % 2 * (each + gap), y + count / 2 * (px(ROW) + gap), each, px(ROW));
                count++;
            }
            row.show(fits, fits ? 1 : 0);
            if (!opened && row.here()) {
                // It opens where the language that is used is.
                scrollTo = Math.max(0, row.top + row.high / 2 - (listTop() + listEnd()) / 2);
                scroll = scrollTo;
            }
        }
        opened = true;
        nothing.set(
                count > 0
                        ? ""
                        : Component.translatable("veyra.language.nothing").getString());
        return y + Math.ceilDiv(count, 2) * (px(ROW) + gap) - gap;
    }

    @Override
    void draw(Canvas canvas) {
        canvas.text(nothing, left + px(SPACE), listTop() + px(24), Colors.MUTED);
        canvas.rect(left + 1, listEnd(), wide - 2, 1, Colors.LINE);
        also.set(Component.translatable("veyra.language.also").getString());
        canvas.text(also, left + px(SPACE), listEnd() + px(FOOT) / 2, Colors.FAINT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        search.hint(Component.translatable("veyra.language.search"));
        search.extractRenderState(graphics);
    }

    private final class Row extends Press {
        private final String code;
        private final String words;
        private final Label name;
        private final Label region;
        private final Motion over = new Motion(120, false);
        private final Motion chosen;

        Row(String code, LanguageInfo info) {
            super(info.toComponent(), () -> choose(code));
            this.code = code;
            words = plain(info.name() + " " + info.region() + " " + code);
            name = new Label(Type.TITLE, info.name());
            region = new Label(Type.NOTE, info.region());
            chosen = new Motion(200, here());
        }

        private boolean here() {
            return code.equals(minecraft.getLanguageManager().getSelected());
        }

        @Override
        void draw(Canvas canvas) {
            over.go(isHovered());
            chosen.go(here());
            float lit = chosen.smooth();
            canvas.round(
                    left,
                    top,
                    wide,
                    high,
                    7,
                    Colors.mix(Colors.ROW, Colors.RAISED, Math.max(0.6F * over.smooth(), lit)));
            canvas.ring(left, top, wide, high, 7, Colors.mix(Colors.LINE, Colors.OFF, lit));
            int text = left + canvas.px(14);
            int side = canvas.px(18);
            int room = wide - canvas.px(28) - side - canvas.px(8);
            name.limit(room);
            region.limit(room);
            int middle = top + high / 2;
            canvas.text(name, text, middle - canvas.px(9), Colors.TEXT);
            canvas.text(region, text, middle + canvas.px(10), Colors.MUTED);
            if (lit > 0) {
                canvas.icon(
                        Icon.CHECK,
                        left + wide - canvas.px(14) - side,
                        middle - side / 2,
                        Math.round(255 * lit) << 24 | Colors.TEXT & 0xFFFFFF);
            }
        }
    }
}
