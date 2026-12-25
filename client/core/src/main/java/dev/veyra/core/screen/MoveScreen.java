// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.HudModule;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Scale;
import dev.veyra.core.ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** The game as it is, with every module that is on ready to be taken somewhere else. */
final class MoveScreen extends Screen {
    private static final int EDGE = 0xD9FFFFFF;
    private static final int DASH = 5;
    private static final int STEP = 4;
    private static final int HIGH = 60;

    private final @Nullable Screen parent;
    private final Label help;
    private TextPress done;
    private int left;
    private int top;
    private int wide;

    MoveScreen(@Nullable Screen parent) {
        super(Component.translatable("veyra.modules.move"));
        this.parent = parent;
        help = new Label(
                Type.TEXT, Component.translatable("veyra.modules.move.about").getString());
    }

    @Override
    protected void init() {
        Modules.moving(true);
        Window window = minecraft.getWindow();
        float unit = Scale.of(window.getGuiScale(), window.getHeight());
        done = addRenderableWidget(new TextPress(null, Component.translatable("gui.done"), true, this::onClose));
        for (HudModule module : Modules.shown()) {
            addRenderableWidget(new Box(module));
        }
        int button = new Label(Type.TITLE, done.getMessage().getString()).width(unit) + Math.round(32 * unit);
        int text = help.width(unit);
        wide = text + button + Math.round(50 * unit);
        int high = Math.round(HIGH * unit);
        left = (window.getWidth() - wide) / 2;
        top = (window.getHeight() - high) / 2;
        int space = Math.round(12 * unit);
        done.put(left + wide - space - button, top + space, button, high - 2 * space);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        Canvas canvas = Canvas.begin(graphics);
        int high = canvas.px(HIGH);
        canvas.round(left - 1, top - 1, wide + 2, high + 2, 10, Colors.EDGE);
        canvas.round(left, top, wide, high, 10, Colors.BACKGROUND);
        canvas.text(help, left + canvas.px(20), top + high / 2, Colors.TEXT);
        canvas.end();
        super.extractRenderState(graphics);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (VeyraClient.OPEN.matches(event)) {
            minecraft.gui.setScreen(null);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(new ModulesScreen(parent));
    }

    @Override
    public void removed() {
        Modules.moving(false);
        Modules.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The outline of a module, which follows the mouse or the arrow keys. */
    private static final class Box extends Press {
        private final HudModule module;
        private double grabX;
        private double grabY;

        Box(HudModule module) {
            super(module.name(), () -> {});
            this.module = module;
        }

        @Override
        void draw(Canvas canvas) {
            int away = canvas.px(3);
            put(
                    module.x() - away,
                    module.y() - away,
                    module.width() == 0 ? 0 : module.width() + 2 * away,
                    module.height() + 2 * away);
            if (module.width() == 0) {
                return;
            }
            int thick = Math.max(1, canvas.px(1.5F));
            int dash = canvas.px(DASH);
            for (int x = left; x < left + wide; x += 2 * dash) {
                int length = Math.min(dash, left + wide - x);
                canvas.rect(x, top, length, thick, EDGE);
                canvas.rect(x, top + high - thick, length, thick, EDGE);
            }
            for (int y = top; y < top + high; y += 2 * dash) {
                int length = Math.min(dash, top + high - y);
                canvas.rect(left, y, thick, length, EDGE);
                canvas.rect(left + wide - thick, y, thick, length, EDGE);
            }
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean twice) {
            int scale = scale();
            grabX = event.x() * scale - module.x();
            grabY = event.y() * scale - module.y();
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy) {
            int scale = scale();
            move((int) Math.round(event.x() * scale - grabX), (int) Math.round(event.y() * scale - grabY));
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int step = Math.round(STEP * unit());
            switch (event.key()) {
                case InputConstants.KEY_LEFT -> move(module.x() - step, module.y());
                case InputConstants.KEY_RIGHT -> move(module.x() + step, module.y());
                case InputConstants.KEY_UP -> move(module.x(), module.y() - step);
                case InputConstants.KEY_DOWN -> move(module.x(), module.y() + step);
                default -> {
                    return false;
                }
            }
            return true;
        }

        @Override
        public void onPress(InputWithModifiers input) {}

        private void move(int x, int y) {
            module.move(x, y, unit());
        }

        private static Window window() {
            return net.minecraft.client.Minecraft.getInstance().getWindow();
        }

        private static int scale() {
            return window().getGuiScale();
        }

        private static float unit() {
            return Scale.of(scale(), window().getHeight());
        }
    }
}
