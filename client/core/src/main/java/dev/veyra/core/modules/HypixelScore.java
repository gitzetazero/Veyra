// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;

/** What the player has done in Bed Wars since the game was opened, counted from what the server says in the chat. */
final class HypixelScore extends HudModule {
    private static final int GAP = 12;

    private final Reading[] readings = {new Reading(), new Reading(), new Reading()};
    private final Tally tally = new Tally();

    HypixelScore() {
        super("hypixel_score", Icon.SCORE, Category.HYPIXEL, new Place(true, false, 16, 280));
    }

    void hear(String text, String own) {
        tally.hear(text, own);
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        int[] now = {tally.kills, tally.finals, tally.beds};
        String[] names = {"veyra.hypixel.kills", "veyra.hypixel.finals", "veyra.hypixel.beds"};
        for (int i = 0; i < now.length; i++) {
            readings[i].value(Integer.toString(now[i]));
            readings[i].detail(I18n.get(names[i]));
        }
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        int wide = 2 * canvas.px(SIDE_SPACE) + 2 * canvas.px(GAP);
        for (Reading reading : readings) {
            wide += reading.width(canvas);
        }
        size(wide, canvas.px(CHIP));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        chip(canvas);
        int x = left + canvas.px(SIDE_SPACE);
        for (Reading reading : readings) {
            reading.draw(canvas, x, top + height() / 2);
            x += reading.width(canvas) + canvas.px(GAP);
        }
    }

    static final class Tally {
        private static final Pattern FINAL = Pattern.compile("\\s*FINAL KILL!\\s*$");
        /** Chat has a name and a colon; what the game says does not. */
        private static final Pattern SAID = Pattern.compile("^[^:]{1,60}: ");

        int kills;
        int finals;
        int beds;

        void hear(String message, String own) {
            String text = message.replaceAll("§.", "").trim();
            if (SAID.matcher(text).find() || own.isEmpty()) {
                return;
            }
            String line = FINAL.matcher(text).replaceAll("");
            boolean last = line.length() < text.length();
            boolean mine = line.matches(".+\\bby " + Pattern.quote(own) + "[.!]?");
            if (!mine || line.startsWith(own + " ")) {
                return;
            }
            if (line.startsWith("BED DESTRUCTION >")) {
                beds++;
            } else if (last) {
                finals++;
            } else {
                kills++;
            }
        }
    }
}
