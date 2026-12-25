// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.Window;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** A window of VEYRA in the middle of the screen, with a title and something longer than itself. All in pixels. */
abstract class Sheet extends Screen {
    static final int HEAD = 60;
    static final int SPACE = 18;
    static final int GAP = 8;
    private static final int MARGIN = 20;
    private static final float QUICK = 16;

    final @Nullable Screen parent;
    private final int wanted;
    private final Label heading = new Label(Type.VALUE);
    private final List<Press> listed = new ArrayList<>();
    private final List<Press> fixed = new ArrayList<>();
    private IconPress close;
    int left;
    int top;
    int wide;
    int high;
    float unit;
    float scroll;
    float scrollTo;
    private int longest;
    private long before;

    Sheet(Component title, @Nullable Screen parent, int wanted) {
        super(title);
        this.parent = parent;
        this.wanted = wanted;
    }

    @Override
    protected void init() {
        listed.clear();
        fixed.clear();
        close = add(new IconPress(Icon.CLOSE, 20, Component.translatable("veyra.close"), this::onClose));
        build();
        place();
    }

    /** Adds everything that can be pressed. */
    abstract void build();

    /** How high it would like to be, in units. */
    abstract int tall();

    /** What does not move at the bottom, in units. */
    int foot() {
        return 0;
    }

    /** What is at the left of the list, in units. */
    int side() {
        return 0;
    }

    /** Puts what does not move in its place. */
    void settle() {}

    /** Puts the list, which starts at `y`, and returns where it ends. */
    abstract int list(int x, int y, int across);

    /** What cannot be pressed. */
    void draw(Canvas canvas) {}

    /** The same, in the list. */
    void drawList(Canvas canvas) {}

    /** Something that is always in the same place. */
    final <T extends Press> T add(T press) {
        fixed.add(press);
        return addRenderableWidget(press);
    }

    /** Something that moves with the list. */
    final <T extends Press> T addListed(T press) {
        listed.add(press);
        return addRenderableWidget(press);
    }

    final void take(@Nullable Press press) {
        if (press != null) {
            fixed.remove(press);
            listed.remove(press);
            removeWidget(press);
        }
    }

    final int px(float units) {
        return Math.round(units * unit);
    }

    final int listTop() {
        return top + px(HEAD);
    }

    final int listEnd() {
        return top + high - px(foot());
    }

    private void place() {
        Window window = minecraft.getWindow();
        unit = ModulesScreen.unit();
        int step = window.getGuiScale();
        wide = Math.min(px(wanted), window.getWidth() - 2 * px(MARGIN));
        high = Math.min(px(tall()), window.getHeight() - 2 * px(MARGIN));
        left = (window.getWidth() - wide) / 2 / step * step;
        top = (window.getHeight() - high) / 2 / step * step;
        int button = px(32);
        close.put(left + wide - px(14) - button, top + px(14), button, button);
        settle();
        int start = listTop() - Math.round(scroll);
        int end = list(left + px(SPACE + side()), start, wide - px(2 * SPACE + side()));
        listed.forEach(press -> press.between(listTop(), listEnd()));
        longest = Math.max(0, end - start + px(SPACE) - (listEnd() - listTop()));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        long now = Util.getMillis();
        float follow = 1 - (float) Math.exp(-QUICK * Math.min(100, now - before) / 1000F);
        before = now;
        scrollTo = Math.clamp(scrollTo, 0, longest);
        scroll += (scrollTo - scroll) * follow;
        place();
        Canvas canvas = Canvas.begin(graphics);
        canvas.round(left, top, wide, high, 10, Colors.BACKGROUND);
        canvas.ring(left, top, wide, high, 10, Colors.EDGE);
        heading.set(title.getString());
        canvas.text(heading, left + px(SPACE), top + px(HEAD) / 2, Colors.TEXT);
        draw(canvas);
        int edge = left + px(side());
        canvas.only(edge + 1, listTop(), left + wide - edge - 2, listEnd() - listTop());
        drawList(canvas);
        canvas.end();
        for (Press press : listed) {
            if (press.isVisible() && press.top + press.high > listTop() && press.top < listEnd()) {
                press.extractRenderState(graphics);
            }
        }
        graphics.disableScissor();
        for (Press press : fixed) {
            if (press.isVisible()) {
                press.extractRenderState(graphics);
            }
        }
        if (longest > 0) {
            bar(graphics);
        }
    }

    private void bar(GuiGraphicsExtractor graphics) {
        Canvas canvas = Canvas.begin(graphics);
        int room = listEnd() - listTop() - px(12);
        int length = Math.max(px(32), room * room / (room + longest));
        int thick = px(2) * 2;
        int y = listTop() + Math.round((room - length) * Math.clamp(scroll / longest, 0, 1));
        canvas.round(left + wide - thick - px(5), y, thick, length, 2, Colors.OFF);
        canvas.end();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double amount) {
        scrollTo = Math.clamp(scrollTo - (int) Math.round(amount * 60 * unit), 0, longest);
        return true;
    }

    @Override
    public void setFocused(@Nullable GuiEventListener next) {
        super.setFocused(next);
        if (next instanceof Press press
                && listed.contains(press)
                && minecraft.getLastInputType().isKeyboard()) {
            int above = listTop() - press.top;
            int below = press.top + press.high + px(SPACE) - listEnd();
            scrollTo = Math.clamp(scrollTo - Math.max(0, above) + Math.max(0, below), 0, longest);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
