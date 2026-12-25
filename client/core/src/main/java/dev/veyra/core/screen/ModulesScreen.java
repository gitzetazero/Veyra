// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.Window;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.modules.Preset;
import dev.veyra.core.option.Option;
import dev.veyra.core.option.Picture;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Scale;
import dev.veyra.core.ui.Type;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** The window with every module, in the middle of the blurred game. */
public final class ModulesScreen extends Screen {
    private static final int WIDTH = 920;
    private static final int HEIGHT = 580;
    private static final int MARGIN = 8;
    private static final int SIDE = 196;
    private static final int HEAD = 60;
    private static final int SPACE = 18;
    private static final int GAP = 10;
    private static final int ROW = 32;
    private static final int INNER = 28;

    /** How fast things go where they have to be: the larger, the sooner. */
    private static final float QUICK = 16;

    /** The place that was open the last time. */
    private static int last;

    private final @Nullable Screen parent;
    private final Label heading = new Label(Type.VALUE);
    private final Label nothing = new Label(Type.TEXT);
    private final Label brand = new Label(Type.TITLE, "VEYRA");
    private final Label person;
    private final Motion opening = new Motion(220, false);
    private final Motion open = new Motion(260, false);
    private final Motion empty = new Motion(200, false);
    private final List<Card> cards = new ArrayList<>();
    private final List<SideRow> places = new ArrayList<>();
    private SearchBox search;
    private SideRow move;
    private SideRow allOff;
    private IconPress close;
    private @Nullable Shop shop;
    private @Nullable Details details;
    private String wanted = "";
    private int left;
    private int top;
    private int wide;
    private int high;
    /** Where the mark of the place that is open is, and where it goes. */
    private float mark = -1;

    private float scroll;
    private float scrollTo;
    private int longest;
    private long before;

    /** `parent` is the screen to go back to, if it is not the game. */
    public ModulesScreen(@Nullable Screen parent) {
        super(Component.translatable("veyra.modules"));
        this.parent = parent;
        person = new Label(Type.TEXT, Minecraft.getInstance().getUser().getName());
    }

    /** How visible a screen of VEYRA is while it opens. */
    static float fade(@Nullable Screen screen) {
        return screen instanceof ModulesScreen modules ? modules.opening.smooth() : 1;
    }

    static float unit() {
        Window window = Minecraft.getInstance().getWindow();
        return Scale.of(window.getGuiScale(), window.getHeight());
    }

    @Override
    protected void init() {
        opening.go(true);
        cards.clear();
        places.clear();
        Details shown = details;
        details = null;
        String near = shop == null ? null : shop.near();
        if (shop != null) {
            shop.close();
        }
        search = addRenderableWidget(new SearchBox(Component.translatable("veyra.modules.search"), this::find));
        search.setValue(wanted);
        for (int i = 0; i < Section.ALL.size(); i++) {
            Section section = Section.ALL.get(i);
            int index = i;
            places.add(addRenderableWidget(new SideRow(
                    section.icon(),
                    section.inner(),
                    section.title(),
                    () -> (int) Modules.ALL.stream()
                            .filter(module -> module.on() && section.has().test(module))
                            .count(),
                    () -> index == last && (wanted.isEmpty() || section.presets()),
                    () -> visit(index))));
        }
        for (Module module : Modules.ALL) {
            Card card = new Card(
                    module, () -> details != null && details.module == module && !leaving(), () -> choose(module));
            cards.add(card);
            addRenderableWidget(card.knob);
            addRenderableWidget(card.star);
            addRenderableWidget(card);
        }
        shop = new Shop(this::addRenderableWidget);
        if (near != null) {
            shop.open(near);
        }
        move = addRenderableWidget(new SideRow(
                Icon.MOVE,
                false,
                Component.translatable("veyra.modules.move"),
                () -> 0,
                () -> false,
                () -> minecraft.gui.setScreen(new MoveScreen(parent))));
        allOff = addRenderableWidget(new SideRow(
                Icon.OFF, false, Component.translatable("veyra.modules.off"), () -> 0, () -> false, () -> {
                    Modules.ALL.forEach(module -> Modules.turn(module, false));
                    shop.check();
                }));
        close = addRenderableWidget(
                new IconPress(Icon.CLOSE, 20, Component.translatable("veyra.close"), this::onClose));
        if (shown != null) {
            choose(shown.module);
        }
        place();
        arrange();
        cards.forEach(Card::snap);
        scroll = scrollTo;
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(search);
    }

    private boolean leaving() {
        return !opened;
    }

    /** Whether the column of a module is there or coming. */
    private boolean opened;

    private void visit(int place) {
        last = place;
        shop.leave();
        shop.check();
        if (Section.ALL.get(place).presets()) {
            opened = false;
        }
        search.setValue("");
        scrollTo = 0;
    }

    private void find(String text) {
        wanted = plain(text.trim());
        scrollTo = 0;
    }

    /** Without accents or capitals, so that nobody has to write them. */
    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    private boolean fits(Module module) {
        return !presets()
                && (wanted.isEmpty()
                        ? Section.ALL.get(last).has().test(module)
                        : plain(module.name().getString() + " " + module.about().getString())
                                .contains(wanted));
    }

    private boolean fits(Preset preset) {
        return plain(preset.name().getString() + " " + preset.about().getString())
                .contains(wanted);
    }

    /** Whether the presets are what is seen. */
    private static boolean presets() {
        return Section.ALL.get(last).presets();
    }

    /** Shows how to change a module, or stops showing it if it was already there. */
    private void choose(Module module) {
        if (details != null && details.module == module && opened) {
            opened = false;
            return;
        }
        leave();
        details = new Details(module);
        opened = true;
        addRenderableWidget(details.reset);
        addRenderableWidget(details.knob);
        details.rows.forEach(this::addRenderableWidget);
    }

    private void leave() {
        if (details != null) {
            removeWidget(details.reset);
            removeWidget(details.knob);
            details.rows.forEach(this::removeWidget);
            details = null;
        }
    }

    /** Everything that does not move. */
    private void place() {
        Window window = minecraft.getWindow();
        float unit = unit();
        wide = Math.min(px(WIDTH, unit), window.getWidth() - 2 * px(MARGIN, unit));
        high = Math.min(px(HEIGHT, unit), window.getHeight() - 2 * px(MARGIN, unit));
        left = (window.getWidth() - wide) / 2;
        top = (window.getHeight() - high) / 2;
        int x = left + px(10, unit);
        int across = px(SIDE - 20, unit);
        int y = top + px(HEAD, unit);
        for (int i = 0; i < places.size(); i++) {
            Section section = Section.ALL.get(i);
            y += section.first() ? px(8, unit) : 0;
            int tall = px(section.inner() ? INNER : ROW, unit);
            places.get(i).put(x, y, across, tall);
            y += tall;
        }
        int foot = top + high - px(62, unit);
        allOff.put(x, foot - px(ROW, unit), across, px(ROW, unit));
        move.put(x, foot - 2 * px(ROW, unit), across, px(ROW, unit));
        int button = px(32, unit);
        close.put(left + wide - px(14, unit) - button, top + px(14, unit), button, button);
    }

    private static int px(float units, float unit) {
        return Math.round(units * unit);
    }

    /** Everything that moves, a little closer to where it has to be. */
    private void arrange() {
        long now = Util.getMillis();
        float follow = 1 - (float) Math.exp(-QUICK * Math.min(100, now - before) / 1000F);
        before = now;
        float unit = unit();
        open.go(opened);
        float out = open.smooth();
        if (!opened && out == 0) {
            leave();
        }
        int space = px(SPACE, unit);
        int gap = px(GAP, unit);
        int listLeft = left + px(SIDE, unit);
        int full = wide - px(SIDE, unit) - 2 * space;
        int column = px(Details.WIDE, unit);
        int room = full - (opened ? column : 0);
        int across = room >= px(470, unit) ? 2 : 1;
        int each = (room - (across - 1) * gap) / across;
        int tall = px(Card.HIGH, unit);
        int count = 0;
        for (Card card : cards) {
            if (fits(card.module)) {
                card.go(count % across * (each + gap), count / across * (tall + gap), each);
                count++;
            } else {
                card.hide();
            }
        }
        int listTop = top + px(HEAD, unit);
        int listHeight = high - px(HEAD, unit) - 1;
        int length = Math.ceilDiv(count, across) * (tall + gap) - gap + space;
        int lengthOfShop = shop.arrange(
                presets(), this::fits, listLeft, listTop, wide - px(SIDE, unit), listHeight, Math.round(scroll), unit);
        if (presets()) {
            length = shop.isNear() ? 0 : lengthOfShop;
            count = lengthOfShop > 0 ? 1 : 0;
        }
        longest = Math.max(0, length - listHeight);
        scrollTo = Math.clamp(scrollTo, 0, longest);
        scroll += (scrollTo - scroll) * follow;
        Card.Between seen = new Card.Between(listTop, listTop + listHeight);
        for (Card card : cards) {
            card.move(follow, listLeft + space, listTop - Math.round(scroll), tall, unit);
            card.between(seen);
        }
        empty.go(count == 0);

        int slide = Math.round(column * out);
        int searchWidth = px(210, unit);
        int free = Math.round(px(56, unit) + (column + px(6, unit) - px(56, unit)) * out);
        heading.set(
                wanted.isEmpty() || presets()
                        ? Section.ALL.get(last).title().getString()
                        : Component.translatable("veyra.modules.found").getString());
        search.hint(Component.translatable(presets() ? "veyra.presets.search" : "veyra.modules.search"));
        search.put(left + wide - free - searchWidth, top + px(13, unit), searchWidth, px(34, unit));
        if (details != null) {
            details.put(left + wide - slide, top, high, unit);
        }
        move.active = !Modules.shown().isEmpty();
        allOff.active = Modules.ALL.stream().anyMatch(Module::on);
        SideRow here = places.get(last);
        mark = mark < 0 ? here.top - top : mark + (here.top - top - mark) * follow;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        extractBlurredBackground(graphics);
        int dim = Math.round((Colors.DIM >>> 24) * opening.smooth()) << 24 | Colors.DIM & 0xFFFFFF;
        graphics.fill(0, 0, width, height, dim);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        arrange();
        float seen = opening.smooth();
        graphics.pose().pushMatrix();
        if (seen < 1) {
            float size = 0.95F + 0.05F * seen;
            graphics.pose().translate(width / 2F, height / 2F);
            graphics.pose().scale(size);
            graphics.pose().translate(-width / 2F, -height / 2F);
        }
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade(seen);
        canvas.round(left - 1, top - 1, wide + 2, high + 2, 10, Colors.EDGE);
        canvas.round(left, top, wide, high, 10, Colors.BACKGROUND);
        side(canvas, seen);
        int side = left + canvas.px(SIDE);
        canvas.rect(side, top + 1, 1, high - 2, Colors.LINE);
        canvas.text(heading, side + canvas.px(SPACE), top + canvas.px(HEAD) / 2, Colors.TEXT);
        if (empty.smooth() > 0) {
            nothing.set(Component.translatable(
                            presets()
                                    ? "veyra.presets.nothing"
                                    : wanted.isEmpty() ? "veyra.modules.no_stars" : "veyra.modules.nothing")
                    .getString());
            canvas.faint(empty.smooth());
            canvas.text(nothing, side + canvas.px(SPACE), top + canvas.px(HEAD + 24), Colors.MUTED);
        }
        canvas.fade(seen);
        int listTop = top + canvas.px(HEAD);
        int listRight = left + wide - Math.round(canvas.px(Details.WIDE) * open.smooth());
        canvas.only(side + 1, listTop, listRight - side - 1, high - canvas.px(HEAD) - 1);
        canvas.end();
        for (Card card : cards) {
            if (card.isVisible() && card.top + card.high > listTop && card.top < top + high) {
                card.extractRenderState(graphics);
                card.knob.extractRenderState(graphics);
                card.star.extractRenderState(graphics);
            }
        }
        shop.draw(graphics, seen);
        graphics.disableScissor();
        places.forEach(place -> place.extractRenderState(graphics));
        move.extractRenderState(graphics);
        allOff.extractRenderState(graphics);
        if (details != null) {
            canvas = Canvas.begin(graphics);
            canvas.only(listRight, top, left + wide - listRight, high);
            canvas.end();
            details.draw(graphics, seen * open.smooth());
            graphics.disableScissor();
        }
        search.extractRenderState(graphics);
        close.extractRenderState(graphics);
        bar(graphics, seen, listTop, listRight);
        graphics.pose().popMatrix();
    }

    private void side(Canvas canvas, float seen) {
        int middle = top + canvas.px(HEAD) / 2;
        int x = left + canvas.px(20);
        canvas.icon(Icon.MARK_LEFT, x, middle - canvas.px(20) / 2, Colors.TEXT);
        canvas.icon(Icon.MARK_RIGHT, x, middle - canvas.px(20) / 2, Colors.TEXT & 0xFFFFFF | 0x80000000);
        canvas.text(brand, x + canvas.px(28), middle, Colors.TEXT);
        SideRow here = places.get(last);
        if (wanted.isEmpty() || presets()) {
            canvas.round(here.left, top + Math.round(mark), here.wide, here.high, 7, Colors.RAISED);
        }
        int foot = top + high - canvas.px(62);
        canvas.rect(left + canvas.px(20), foot + canvas.px(6), canvas.px(SIDE - 40), 1, Colors.LINE);
        int face = canvas.px(28);
        int faceY = foot + canvas.px(20);
        PlayerSkin skin = minecraft
                .getSkinManager()
                .createLookup(minecraft.getGameProfile(), false)
                .get();
        PlayerFaceExtractor.extractRenderState(canvas.graphics(), skin, x, faceY, face, canvas.seen(0xFFFFFFFF));
        person.limit(canvas.px(SIDE - 72));
        canvas.text(person, x + face + canvas.px(12), faceY + face / 2, Colors.TEXT);
    }

    /** How much of the list is seen, only when there is more. */
    private void bar(GuiGraphicsExtractor graphics, float seen, int listTop, int listRight) {
        if (longest <= 0) {
            return;
        }
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade(seen);
        int room = high - canvas.px(HEAD + 12);
        int length = Math.max(canvas.px(32), room * room / (room + longest));
        int thick = canvas.px(2) * 2;
        int y = listTop + Math.round((room - length) * Math.clamp(scroll / longest, 0, 1));
        canvas.round(listRight - thick - canvas.px(5), y, thick, length, 2, Colors.OFF);
        canvas.end();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double amount) {
        float unit = unit();
        int pixels = -(int) Math.round(amount * Card.HIGH * unit);
        if (details != null && x * minecraft.getWindow().getGuiScale() > left + wide - px(Details.WIDE, unit)) {
            details.scroll(pixels / 2);
        } else {
            scrollTo = Math.clamp(scrollTo + pixels, 0, longest);
        }
        return true;
    }

    /** An image goes to the module that is open. */
    @Override
    public void onFilesDrop(List<Path> files) {
        if (details == null || files.isEmpty()) {
            return;
        }
        for (Option option : details.module.options()) {
            if (option instanceof Picture picture && picture.take(files.getFirst())) {
                details.uses();
                return;
            }
        }
    }

    @Override
    public void setFocused(@Nullable GuiEventListener next) {
        super.setFocused(next);
        if (next instanceof Press press && minecraft.getLastInputType().isKeyboard()) {
            for (Card card : cards) {
                if (press == card || press == card.knob || press == card.star) {
                    float unit = unit();
                    int listTop = top + px(HEAD, unit);
                    int above = listTop - card.top;
                    int below = card.top + card.high + px(SPACE, unit) - top - high;
                    scrollTo = Math.clamp(scrollTo - Math.max(0, above) + Math.max(0, below), 0, longest);
                }
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() && presets() && shop.isNear()) {
            shop.leave();
            return true;
        }
        if (VeyraClient.OPEN.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        Modules.save();
        if (shop != null) {
            shop.close();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return parent != null;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
