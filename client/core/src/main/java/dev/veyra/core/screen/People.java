// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.link.Crew;
import dev.veyra.core.link.Link;
import dev.veyra.core.menu.Stage;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The accounts of the launcher. The one that is pressed plays from then on, here and there. */
public final class People extends Sheet {
    private static final int WIDTH = 400;
    private static final int ROW = 56;
    private static final int SHOWN = 6;
    private static final int FOOT = 64;

    private final List<Row> rows = new ArrayList<>();
    private final Label note = new Label(Type.NOTE);
    private final Label code = new Label(Type.VALUE);
    private List<Crew.Account> known = List.of();
    private String asked = "";
    private String problem = "";
    private TextPress add;
    private TextPress skin;
    private @Nullable TextPress copy;
    private @Nullable TextPress cancel;

    public People(@Nullable Screen parent) {
        super(Component.translatable("veyra.people"), parent, WIDTH);
    }

    @Override
    void build() {
        rows.clear();
        known = Crew.all();
        known.forEach(account -> rows.add(addListed(new Row(account))));
        asked = Crew.code();
        copy = null;
        cancel = null;
        if (!asked.isEmpty()) {
            copy = addListed(new TextPress(
                    null,
                    Component.translatable("veyra.people.copy"),
                    true,
                    () -> minecraft.keyboardHandler.setClipboard(asked)));
            cancel = addListed(new TextPress(null, Component.translatable("gui.cancel"), false, Crew::cancel));
        }
        skin = add(new TextPress(
                Icon.LOOKS,
                Component.translatable("veyra.wardrobe"),
                false,
                () -> minecraft.gui.setScreen(new Wardrobe(this))));
        add = add(new TextPress(
                Icon.PLAYERS, Component.translatable("veyra.people.add"), false, () -> Crew.add(this::told)));
    }

    private void told(String code) {
        problem = code;
    }

    @Override
    int tall() {
        int inside = Math.min(SHOWN, Math.max(1, rows.size())) * (ROW + GAP) - GAP;
        return HEAD + inside + (words().isEmpty() ? 0 : 34) + (asked.isEmpty() ? 0 : 100) + SPACE + FOOT;
    }

    @Override
    int foot() {
        return FOOT;
    }

    /** What has to be said, under the accounts. */
    private String words() {
        if (!Link.open()) {
            return Problem.say(Link.CLOSED);
        }
        String wrong = problem.isEmpty() ? Crew.problem() : problem;
        if (!wrong.isEmpty()) {
            return Problem.say(wrong);
        }
        return minecraft != null && minecraft.level != null
                ? Component.translatable("veyra.people.later").getString()
                : "";
    }

    @Override
    void settle() {
        int tall = px(36);
        int y = listEnd() + (px(FOOT) - tall) / 2;
        int air = px(20);
        int across = add.width(unit) + air;
        add.put(left + px(8), y, across, tall);
        int other = skin.width(unit) + air;
        skin.put(left + wide - px(8) - other, y, other, tall);
        boolean open = Link.open();
        add.show(open && asked.isEmpty(), 1);
        skin.show(true, 1);
    }

    @Override
    int list(int x, int y, int across) {
        for (Row row : rows) {
            row.put(x, y, across, px(ROW));
            y += px(ROW + GAP);
        }
        if (rows.isEmpty()) {
            y += px(ROW + GAP);
        }
        y -= px(GAP);
        if (copy != null && cancel != null) {
            int tall = px(34);
            int first = copy.width(unit) + px(28);
            int at = y + px(62);
            copy.put(x, at, first, tall);
            cancel.put(x + first + px(4), at, cancel.width(unit) + px(24), tall);
            y += px(100);
        }
        return words().isEmpty() ? y : y + px(34);
    }

    @Override
    void drawList(Canvas canvas) {
        int x = left + px(SPACE);
        int y = listTop() - Math.round(scroll) + px(Math.max(1, rows.size()) * (ROW + GAP) - GAP);
        note.limit(wide - 2 * px(SPACE));
        if (!asked.isEmpty()) {
            note.set(Component.translatable("veyra.people.code").getString());
            canvas.text(note, x, y + px(18), Colors.MUTED);
            code.set(asked);
            canvas.text(code, x, y + px(43), Colors.TEXT);
            y += px(100);
        }
        String words = words();
        if (!words.isEmpty() && asked.isEmpty()) {
            note.set(words);
            canvas.text(note, x, y + px(20), minecraft.level != null && Link.open() ? Colors.MUTED : Colors.WARNING);
        }
    }

    @Override
    void draw(Canvas canvas) {
        canvas.rect(left + 1, listEnd(), wide - 2, 1, Colors.LINE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (known != Crew.all() || !asked.equals(Crew.code())) {
            rebuildWidgets();
        }
        if (minecraft.level == null) {
            // Who leaves and who comes, while the accounts are open.
            Stage.draw(graphics, width, height);
        }
        super.extractRenderState(graphics);
    }

    private final class Row extends Press {
        private final Crew.Account account;
        private final Label name;
        private final Label kind;
        private final Motion over = new Motion(120, false);
        private final Motion chosen;

        Row(Crew.Account account) {
            super(Component.literal(account.name()), () -> {
                problem = "";
                Crew.choose(account, People.this::told);
            });
            this.account = account;
            name = new Label(Type.TITLE, account.name());
            kind = new Label(
                    Type.NOTE,
                    Component.translatable(account.premium() ? "veyra.people.premium" : "veyra.people.offline")
                            .getString());
            chosen = new Motion(200, here());
        }

        private boolean here() {
            return account.id().equals(Crew.active());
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
            int face = canvas.px(32);
            int x = left + canvas.px(12);
            int middle = top + high / 2;
            if (account.face() == null) {
                PlayerFaceExtractor.extractRenderState(
                        canvas.graphics(),
                        DefaultPlayerSkin.get(account.uuid()),
                        x,
                        middle - face / 2,
                        face,
                        0xFFFFFFFF);
            } else {
                canvas.graphics()
                        .blit(GuiPipeline.TEXTURED, account.face(), x, middle - face / 2, 0, 0, face, face, face, face);
            }
            int text = x + face + canvas.px(12);
            int side = canvas.px(18);
            name.limit(left + wide - text - side - canvas.px(20));
            canvas.text(name, text, middle - canvas.px(9), Colors.TEXT);
            canvas.text(kind, text, middle + canvas.px(10), Colors.MUTED);
            if (lit > 0) {
                canvas.icon(
                        Icon.CHECK,
                        left + wide - canvas.px(14) - side,
                        middle - side / 2,
                        Math.round(255 * lit) << 24 | Colors.TEXT & 0xFFFFFF);
            }
        }
    }

    /** Copying works with the keyboard too. */
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (!asked.isEmpty() && event.key() == InputConstants.KEY_C && event.hasControlDownWithQuirk()) {
            minecraft.keyboardHandler.setClipboard(asked);
            return true;
        }
        return super.keyPressed(event);
    }
}
