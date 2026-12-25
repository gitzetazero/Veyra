// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Waits a little before going into a server again. */
public final class Again extends Screen {
    private final Screen parent;
    private final Runnable go;
    private int left;

    public Again(Component what, int ticks, Screen parent, Runnable go) {
        super(what);
        this.parent = parent;
        this.go = go;
        left = ticks;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose())
                .bounds(width / 2 - 100, height / 4 + 132, 200, 20)
                .build());
    }

    @Override
    public void tick() {
        if (--left == 0) {
            go.run();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(font, title, width / 2, height / 2 - 50, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
