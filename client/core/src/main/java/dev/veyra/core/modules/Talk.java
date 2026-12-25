// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** The chat, easier to read. */
public final class Talk extends Module {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final int GRAY = 0x8C929B;
    private static final float[] DARK = {0, 0.28F, -1};

    private final Toggle together = has(new Toggle("together", true));
    private final Toggle time = has(new Toggle("time", false));
    private final Toggle slides = has(new Toggle("slides", true));
    private final Choice back = has(new Choice("chat_back", "none", "soft", "game"));
    private final Label line = new Label(Type.TEXT);
    private String last = "";
    private @Nullable Component shown;
    private int times = 1;
    private long since;

    Talk() {
        super("chat", Icon.TALK, Category.SCREEN);
    }

    /** A new message: whether it is the same as the one before, which it takes the place of. */
    public boolean same(Component message, @Nullable Component before) {
        since = Util.getMillis();
        String text = message.getString();
        boolean same =
                on() && together.on() && before != null && before == shown && text.equals(last) && !text.isBlank();
        times = same ? times + 1 : 1;
        last = text;
        return same;
    }

    /** The same message with the time and how many times it has come. */
    public Component dress(Component message) {
        shown = dressed(message);
        return shown;
    }

    private Component dressed(Component message) {
        if (!on() || !time.on() && times == 1) {
            return message;
        }
        var all = Component.empty();
        if (time.on()) {
            all.append(Component.literal(LocalTime.now().format(TIME) + "  ").withColor(GRAY));
        }
        all.append(message);
        if (times > 1) {
            all.append(Component.literal("  ×" + times).withColor(GRAY));
        }
        return all;
    }

    /** How far below its place the chat is, in lines. */
    public float below() {
        return on() && slides.on() ? 1 - Motion.ease((Util.getMillis() - since) / 220F) : 0;
    }

    /** How dark the game's own background has to be. */
    public float dark(float usual) {
        float wanted = DARK[back.index()];
        return !on() || wanted < 0 ? usual : wanted;
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        int high = canvas.px(26);
        String[] said = {"<Alex> gg", "<Steve> gg", "<Alex> ¡otra!"};
        int repeated = 1 + (int) (Util.getMillis() / 1000 % 4);
        for (int i = 0; i < said.length; i++) {
            int top = y + height - canvas.px(12) - (said.length - i) * high;
            float dark = dark(0.5F);
            canvas.rect(x, top, width, high, Math.round(255 * dark) << 24);
            boolean more = together.on() && i == 2 && repeated > 1;
            line.set((time.on() ? "18:0" + i + "  " : "") + said[i] + (more ? "  ×" + repeated : ""));
            canvas.text(line, x + canvas.px(12), top + high / 2, Colors.TEXT);
        }
    }
}
