// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.link.Worn;
import dev.veyra.core.menu.Person;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** The skin and the cape of the account, and the skins of others to try on. */
public final class Wardrobe extends Sheet {
    private static final int WIDTH = 760;
    private static final int HEIGHT = 560;
    private static final int SIDE = 250;
    private static final int TITLE = 34;
    private static final int TILE = 78;
    private static final int SKIN = 124;
    private static final int CAPE = 96;

    /** A name is looked for when nothing has been typed for this long. */
    private static final int CALM = 700;

    private static final float FRONT = 22;
    private static final float BACK = 202;

    private final Label who = new Label(Type.TITLE);
    private final Label note = new Label(Type.NOTE);
    private final Label capes = new Label(Type.DETAIL);
    private final Label kept = new Label(Type.DETAIL);
    private final Label none = new Label(Type.NOTE);
    private final List<Tile> capeTiles = new ArrayList<>();
    private final List<Tile> keptTiles = new ArrayList<>();
    private SearchBox search;
    private TextPress wear;
    private TextPress back;
    private String wanted = "";
    private long typed;
    private Worn.@Nullable All all;
    /** What is being tried on. Nothing, if it is what the account wears. */
    private Worn.@Nullable Look tried;

    private boolean busy = true;
    private boolean done;
    private String problem = "";
    private float turned = FRONT;
    private float turnTo = FRONT;
    private long before;
    private boolean asked;

    public Wardrobe(@Nullable Screen parent) {
        super(Component.translatable("veyra.wardrobe"), parent, WIDTH);
    }

    @Override
    void build() {
        if (!asked) {
            asked = true;
            Worn.open(this::take);
        }
        search = addRenderableWidget(new SearchBox(Component.translatable("veyra.wardrobe.search"), this::typed));
        search.setMaxLength(16);
        search.setValue(wanted);
        wear = add(new TextPress(null, Component.translatable("veyra.wardrobe.wear"), true, this::wear));
        back = add(new TextPress(null, Component.translatable("veyra.wardrobe.back"), false, () -> tried = null));
        capeTiles.clear();
        keptTiles.clear();
        if (all == null) {
            return;
        }
        if (!all.capes().isEmpty()) {
            boolean no = all.capes().stream().noneMatch(Worn.Cape::worn);
            capeTiles.add(addListed(
                    new Tile(Component.translatable("veyra.wardrobe.none"), null, 10, 16, no, () -> wearCape(null))));
        }
        for (Worn.Cape cape : all.capes()) {
            capeTiles.add(addListed(new Tile(
                    Component.literal(cape.name()), cape.picture(), 10, 16, cape.worn(), () -> wearCape(cape.id()))));
        }
        int number = 0;
        for (Worn.Look look : all.kept()) {
            number++;
            keptTiles.add(addListed(new Tile(
                    Component.translatable("veyra.wardrobe.number", number),
                    look.front(),
                    16,
                    32,
                    false,
                    () -> wear(look))));
        }
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    @Override
    int tall() {
        return HEIGHT;
    }

    @Override
    int side() {
        return SIDE;
    }

    private void take(Worn.@Nullable All next, String wrong) {
        busy = false;
        problem = wrong;
        if (next != null) {
            all = next;
        }
        if (minecraft != null && minecraft.gui.screen() == this) {
            wanted = search.getValue();
            boolean writing = search.isFocused();
            rebuildWidgets();
            if (writing) {
                setFocused(search);
            }
        }
    }

    private void typed(String name) {
        if (!name.equals(wanted)) {
            wanted = name;
            typed = Util.getMillis();
        }
    }

    private void find() {
        typed = 0;
        String name = wanted.trim();
        if (name.isEmpty() || busy) {
            return;
        }
        begin();
        Worn.find(
                name,
                look -> {
                    busy = false;
                    tried = look;
                    turnTo = FRONT;
                },
                wrong -> {
                    busy = false;
                    problem = wrong;
                });
    }

    private void begin() {
        busy = true;
        done = false;
        problem = "";
    }

    /** Tries on one that has been worn before. */
    private void wear(Worn.Look look) {
        tried = look;
        done = false;
        problem = "";
        turnTo = FRONT;
    }

    private void wear() {
        Worn.Look look = tried;
        if (look == null || busy) {
            return;
        }
        begin();
        Worn.wear(look, (next, wrong) -> {
            if (next != null) {
                tried = null;
                done = true;
            }
            take(next, wrong);
        });
    }

    private void wearCape(@Nullable String id) {
        if (busy) {
            return;
        }
        begin();
        turnTo = BACK;
        Worn.wearCape(id, (next, wrong) -> {
            done = next != null;
            take(next, wrong);
        });
    }

    @Override
    void settle() {
        int across = px(330);
        search.put(left + wide - px(56) - across, top + px(13), across, px(34));
        int full = px(SIDE - 2 * SPACE);
        int tall = px(38);
        int y = top + high - px(SPACE) - tall;
        back.put(left + px(SPACE), y, full, tall);
        wear.put(left + px(SPACE), y - tall - px(4), full, tall);
        wear.show(tried != null && !busy, tried == null ? 0 : busy ? 0.5F : 1);
        back.show(tried != null, tried == null ? 0 : 1);
    }

    @Override
    int list(int x, int y, int across) {
        if (all == null) {
            return y;
        }
        y += px(TITLE);
        y = capeTiles.isEmpty() ? y + px(22) : tiles(capeTiles, x, y, across, CAPE);
        if (!keptTiles.isEmpty()) {
            y = tiles(keptTiles, x, y + px(TITLE + 8), across, SKIN);
        }
        return y;
    }

    private int tiles(List<Tile> tiles, int x, int y, int across, int tall) {
        int gap = px(GAP);
        int columns = Math.max(1, (across + gap) / (px(TILE) + gap));
        int each = (across + gap) / columns - gap;
        for (int i = 0; i < tiles.size(); i++) {
            tiles.get(i).put(x + i % columns * (each + gap), y + i / columns * (px(tall) + gap), each, px(tall));
        }
        return y + Math.ceilDiv(tiles.size(), columns) * (px(tall) + gap) - gap;
    }

    @Override
    void drawList(Canvas canvas) {
        int x = left + px(SIDE + SPACE);
        int y = listTop() - Math.round(scroll);
        if (all == null) {
            return;
        }
        capes.set(Component.translatable("veyra.wardrobe.capes").getString());
        canvas.text(capes, x, y + px(TITLE - 18), Colors.MUTED);
        if (capeTiles.isEmpty()) {
            none.set(Component.translatable("veyra.wardrobe.noCapes").getString());
            none.limit(wide - px(SIDE + 2 * SPACE));
            canvas.text(none, x, y + px(TITLE + 8), Colors.FAINT);
        }
        if (!keptTiles.isEmpty()) {
            kept.set(Component.translatable("veyra.wardrobe.kept").getString());
            canvas.text(kept, x, keptTiles.getFirst().top - px(18), Colors.MUTED);
        }
    }

    /** What has to be said, under the body. */
    private String words() {
        if (!problem.isEmpty()) {
            return Problem.say(problem);
        }
        String key = busy ? "wait" : tried != null ? "" : done ? "done" : "help";
        return key.isEmpty()
                ? ""
                : Component.translatable("veyra.wardrobe." + key).getString();
    }

    @Override
    void draw(Canvas canvas) {
        long now = Util.getMillis();
        turned += (turnTo - turned) * (1 - (float) Math.exp(-7 * Math.min(100, now - before) / 1000F));
        before = now;
        if (typed != 0 && now - typed > CALM) {
            find();
        }
        canvas.rect(left + 1, listTop(), wide - 2, 1, Colors.LINE);
        canvas.rect(left + px(SIDE), listTop(), 1, listEnd() - listTop() - 1, Colors.LINE);
        PlayerSkin own = Stage.person().skin();
        PlayerSkin skin = tried == null || tried.skin() == null
                ? own
                : new PlayerSkin(
                        tried.skin().body(),
                        own.cape(),
                        own.elytra(),
                        tried.skin().model(),
                        true);
        int middle = left + px(SIDE) / 2;
        Person.show(canvas, middle, top + px(HEIGHT - 196), px(270), turned, skin);
        String name = tried == null
                ? Stage.person().name()
                : tried.player().isEmpty()
                        ? Component.translatable("veyra.wardrobe.yours").getString()
                        : tried.player();
        who.limit(px(SIDE - 2 * SPACE));
        who.set(name);
        canvas.text(who, middle - who.width(unit) / 2, top + px(HEIGHT - 172), Colors.TEXT);
        note.limit(px(SIDE - 2 * SPACE));
        int y = top + px(HEIGHT - 146);
        for (String line : lines(words())) {
            note.set(line);
            canvas.text(note, middle - note.width(unit) / 2, y, problem.isEmpty() ? Colors.MUTED : Colors.WARNING);
            y += px(18);
        }
    }

    /** Cuts words into lines that fit under the body. */
    private List<String> lines(String words) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        Label ruler = new Label(Type.NOTE);
        for (String word : words.split(" ")) {
            ruler.set(line + " " + word);
            if (!line.isEmpty() && ruler.width(unit) > px(SIDE - 2 * SPACE)) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        search.hint(Component.translatable("veyra.wardrobe.search"));
        search.extractRenderState(graphics);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (search.isFocused() && event.isConfirmation()) {
            find();
            return true;
        }
        return super.keyPressed(event);
    }

    /** The body turns with the mouse. */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double x, double y) {
        int pixel = minecraft.getWindow().getGuiScale();
        if (event.x() * pixel < left + px(SIDE) && event.x() * pixel > left && event.y() * pixel > listTop()) {
            turnTo -= (float) x * pixel / unit;
            return true;
        }
        return super.mouseDragged(event, x, y);
    }

    /** A picture that can be pressed. Its name is under it only if it is a cape. */
    private final class Tile extends Press {
        private final @Nullable Identifier picture;
        private final int across;
        private final int down;
        private final boolean worn;
        private final Label name;
        private final Motion over = new Motion(120, false);

        Tile(Component name, @Nullable Identifier picture, int across, int down, boolean worn, Runnable action) {
            super(name, action);
            this.picture = picture;
            this.across = across;
            this.down = down;
            this.worn = worn;
            this.name = new Label(Type.NOTE, name.getString());
        }

        @Override
        void draw(Canvas canvas) {
            over.go(isHovered());
            canvas.round(left, top, wide, high, 7, Colors.mix(Colors.ROW, Colors.RAISED, over.smooth()));
            canvas.ring(left, top, wide, high, 7, worn ? Colors.KNOB : Colors.LINE);
            boolean cape = down == 16;
            int room = high - canvas.px(cape ? 36 : 20);
            int middle = left + wide / 2;
            if (picture != null) {
                // Each of its dots takes the same.
                int dot = Math.max(1, room / down);
                int y = top + canvas.px(10) + (room - dot * down) / 2;
                canvas.graphics()
                        .blit(
                                GuiPipeline.TEXTURED,
                                picture,
                                middle - dot * across / 2,
                                y,
                                0,
                                0,
                                dot * across,
                                dot * down,
                                dot * across,
                                dot * down);
            } else {
                int side = canvas.px(18);
                canvas.icon(Icon.CLOSE, middle - side / 2, top + canvas.px(10) + (room - side) / 2, Colors.FAINT);
            }
            if (cape) {
                name.limit(wide - canvas.px(10));
                canvas.text(
                        name,
                        middle - name.width(canvas.unit()) / 2,
                        top + high - canvas.px(14),
                        worn ? Colors.TEXT : Colors.MUTED);
            }
        }
    }
}
