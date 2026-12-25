// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.Window;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Scale;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The window where modules are turned on and off, in the middle of the blurred game. */
public final class ModulesScreen extends Screen {
    private static final int WIDTH = 440;
    private static final int HEIGHT = 600;
    private static final int MARGIN = 8;
    private static final int TITLE = 44;
    private static final int FOOT = 56;
    private static final int ROW = 60;
    private static final int LIST_SPACE = 8;
    private static final int LIST_TOP = 6;

    private final @Nullable Screen parent;
    private final Label heading;
    private final Motion opening = new Motion(180, false);
    private final List<ModuleRow> rows = new ArrayList<>();
    private TextPress move;
    private TextPress allOff;
    private int left;
    private int top;
    private int wide;
    private int high;
    private int scroll;

    /** `parent` is the screen to go back to, if it is not the game. */
    public ModulesScreen(@Nullable Screen parent) {
        super(Component.translatable("veyra.modules"));
        this.parent = parent;
        heading = new Label(Type.TITLE, title.getString());
    }

    /** How visible a screen of VEYRA is while it opens. */
    static float fade(@Nullable Screen screen) {
        return screen instanceof ModulesScreen modules ? modules.opening.smooth() : 1;
    }

    @Override
    protected void init() {
        opening.go(true);
        rows.clear();
        for (Module module : Modules.ALL) {
            rows.add(addRenderableWidget(new ModuleRow(module, () -> turn(module))));
        }
        move = addRenderableWidget(new TextPress(
                Icon.MOVE,
                Component.translatable("veyra.modules.move"),
                false,
                () -> minecraft.gui.setScreen(new MoveScreen(parent))));
        allOff = addRenderableWidget(new TextPress(null, Component.translatable("veyra.modules.off"), false, () -> {
            Modules.ALL.forEach(module -> Modules.turn(module, false));
            refresh();
        }));
        CloseButton close = addRenderableWidget(new CloseButton(this::onClose));

        Window window = minecraft.getWindow();
        float unit = Scale.of(window.getGuiScale(), window.getHeight());
        wide = Math.min(Math.round(WIDTH * unit), window.getWidth());
        high = Math.min(Math.round(HEIGHT * unit), window.getHeight() - 2 * Math.round(MARGIN * unit));
        left = (window.getWidth() - wide) / 2;
        top = (window.getHeight() - high) / 2;
        int title = Math.round(TITLE * unit);
        close.put(left + wide - Math.round(46 * unit), top, Math.round(46 * unit), title);
        scrollTo(scroll, unit);
        placeFoot(unit);
        refresh();
    }

    private void placeFoot(float unit) {
        int foot = Math.round(FOOT * unit);
        int button = Math.round(36 * unit);
        int y = top + high - foot + (foot - button) / 2;
        int side = Math.round(12 * unit);
        int moveWidth = new Label(Type.TEXT, move.getMessage().getString()).width(unit) + Math.round(42 * unit);
        int offWidth = new Label(Type.TEXT, allOff.getMessage().getString()).width(unit) + Math.round(16 * unit);
        move.put(left + side, y, moveWidth, button);
        allOff.put(left + wide - side - offWidth, y, offWidth, button);
    }

    private int listTop(float unit) {
        return top + Math.round(TITLE * unit);
    }

    private int listHeight(float unit) {
        return high - Math.round(TITLE * unit) - Math.round(FOOT * unit);
    }

    private void scrollTo(int wanted, float unit) {
        int row = Math.round(ROW * unit);
        int space = Math.round(LIST_TOP * unit);
        int longest = Math.max(0, rows.size() * row + 2 * space - listHeight(unit));
        scroll = Math.clamp(wanted, 0, longest);
        int side = Math.round(LIST_SPACE * unit);
        for (int i = 0; i < rows.size(); i++) {
            rows.get(i).put(left + side, listTop(unit) + space + i * row - scroll, wide - 2 * side, row);
        }
    }

    private void turn(Module module) {
        Modules.turn(module, !module.on());
        refresh();
    }

    private void refresh() {
        allOff.active = Modules.ALL.stream().anyMatch(Module::on);
        move.active = !Modules.shown().isEmpty();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        extractBlurredBackground(graphics);
        int dim = Math.round((Colors.DIM >>> 24) * opening.smooth()) << 24 | Colors.DIM & 0xFFFFFF;
        graphics.fill(0, 0, width, height, dim);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Canvas canvas = Canvas.begin(graphics);
        canvas.fade(opening.smooth());
        canvas.round(left - 1, top - 1, wide + 2, high + 2, 10, Colors.EDGE);
        canvas.round(left, top, wide, high, 10, Colors.BACKGROUND);
        int middle = top + canvas.px(TITLE) / 2;
        int mark = left + canvas.px(20);
        canvas.icon(Icon.MARK_LEFT, mark, middle - canvas.px(20) / 2, Colors.TEXT);
        canvas.icon(Icon.MARK_RIGHT, mark, middle - canvas.px(20) / 2, Colors.TEXT & 0xFFFFFF | 0x80000000);
        canvas.text(heading, mark + canvas.px(28), middle, Colors.TEXT);
        canvas.rect(left, top + high - canvas.px(FOOT), wide, 1, Colors.LINE);
        int listTop = listTop(canvas.unit());
        int listHeight = listHeight(canvas.unit());
        canvas.only(left, listTop, wide, listHeight);
        canvas.end();
        rows.forEach(row -> row.extractRenderState(graphics));
        graphics.disableScissor();
        children().stream()
                .filter(child -> child instanceof Press && !(child instanceof ModuleRow))
                .forEach(child -> ((Press) child).extractRenderState(graphics));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        // Rows that are out of sight are under the title or the foot.
        int y = (int) (event.y() * minecraft.getWindow().getGuiScale());
        float unit = unit();
        boolean onList = y >= listTop(unit) && y < listTop(unit) + listHeight(unit);
        for (ModuleRow row : rows) {
            row.active = onList;
        }
        boolean used = super.mouseClicked(event, twice);
        for (ModuleRow row : rows) {
            row.active = true;
        }
        return used;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double amount) {
        scrollTo(scroll - (int) Math.round(amount * ROW * unit()), unit());
        return true;
    }

    @Override
    public void setFocused(@Nullable GuiEventListener next) {
        super.setFocused(next);
        if (next instanceof ModuleRow row) {
            float unit = unit();
            int above = listTop(unit) - row.top;
            int below = row.top + row.high - listTop(unit) - listHeight(unit);
            scrollTo(scroll - Math.max(0, above) + Math.max(0, below), unit);
        }
    }

    private float unit() {
        Window window = minecraft.getWindow();
        return Scale.of(window.getGuiScale(), window.getHeight());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (VeyraClient.OPEN.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        Modules.save();
    }

    @Override
    public boolean isPauseScreen() {
        return parent != null;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private static final class CloseButton extends Press {
        private final Motion over = new Motion(120, false);

        CloseButton(Runnable action) {
            super(Component.translatable("gui.close"), action);
        }

        @Override
        void draw(Canvas canvas) {
            over.go(isHovered());
            int side = canvas.px(20);
            canvas.icon(
                    Icon.CLOSE,
                    left + (wide - side) / 2,
                    top + (high - side) / 2,
                    Colors.mix(Colors.MUTED, Colors.TEXT, over.smooth()));
        }
    }
}
