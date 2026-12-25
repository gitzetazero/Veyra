// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.OldServers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Every version that a server can be played with. The first choice is that VEYRA finds it out. */
public final class Versions extends OptionsSubScreen {
    private final ServerData server;
    private @Nullable Names names;

    public Versions(Screen before, ServerData server) {
        super(before, Minecraft.getInstance().options, Component.translatable("veyra.version"));
        this.server = server;
    }

    /** What is written for a version, or for none. */
    public static Component name(@Nullable String version) {
        return version == null ? Component.translatable("veyra.version.auto") : Component.literal(version);
    }

    @Override
    protected void addOptions() {}

    @Override
    protected void addContents() {
        names = layout.addToContents(new Names());
    }

    @Override
    protected void repositionElements() {
        super.repositionElements();
        if (names != null) {
            names.updateSize(width, layout);
        }
    }

    private final class Names extends ObjectSelectionList<Names.Row> {
        Names() {
            super(Versions.this.minecraft, Versions.this.width, Versions.this.height - 66, 33, 18);
            add(null);
            OldServers.names().forEach(this::add);
            if (getSelected() != null) {
                centerScrollOn(getSelected());
            }
        }

        private void add(@Nullable String version) {
            Row row = new Row(version);
            addEntry(row);
            String now = OldServers.chosen(server);
            if (version == null ? now == null : version.equals(now)) {
                setSelected(row);
            }
        }

        final class Row extends ObjectSelectionList.Entry<Row> {
            private final @Nullable String version;

            Row(@Nullable String version) {
                this.version = version;
            }

            @Override
            public void extractContent(GuiGraphicsExtractor graphics, boolean over) {
                graphics.centeredText(font, name(version), Names.this.width / 2, getContentYMiddle() - 4, -1);
            }

            private void choose() {
                setSelected(this);
                OldServers.choose(server, version);
                onClose();
            }

            @Override
            public boolean keyPressed(KeyEvent event) {
                if (event.isSelection()) {
                    choose();
                    return true;
                }
                return super.keyPressed(event);
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
                if (event.isLeftMouse()) {
                    choose();
                    return true;
                }
                return false;
            }

            @Override
            public Component getNarration() {
                return Component.translatable("narrator.select", name(version));
            }
        }
    }
}
