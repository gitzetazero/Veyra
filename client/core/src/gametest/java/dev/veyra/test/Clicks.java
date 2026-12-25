// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import dev.veyra.core.menu.Framed;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;

/** What the tests share: finding things by their words and pressing them with the mouse. */
final class Clicks {
    private Clicks() {}

    static void on(ClientGameTestContext context, String name) {
        int[] place = context.computeOnClient(client -> {
            Screen screen = client.gui.screen();
            AbstractWidget widget = all(screen.children())
                    .filter(found -> found.getMessage().getString().equals(name))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("There is no " + name + " in " + screen + ", only "
                            + all(screen.children())
                                    .map(found -> found.getMessage().getString())
                                    .toList()));
            int scale = client.getWindow().getGuiScale();
            return new int[] {
                (widget.getX() + widget.getWidth() / 2) * scale, (widget.getY() + widget.getHeight() / 2) * scale
            };
        });
        context.getInput().setCursorPos(place[0], place[1]);
        context.getInput().pressMouse(1);
        context.waitTick();
    }

    /** The names of what is out of the window of a screen, if it has one. */
    static String outside(Screen screen) {
        ScreenRectangle frame = ((Framed) screen).veyra$frame();
        if (frame == null) {
            return "";
        }
        return screen.children().stream()
                .filter(child -> child instanceof AbstractWidget)
                .map(child -> (AbstractWidget) child)
                // Some lists go from side to side of the screen and only their rows count.
                .filter(widget -> !(widget instanceof AbstractScrollArea) || widget.getWidth() < screen.width)
                .filter(widget -> widget.isVisible()
                        && (widget.getX() < frame.left()
                                || widget.getY() < frame.top()
                                || widget.getX() + widget.getWidth() > frame.right()
                                || widget.getY() + widget.getHeight() > frame.bottom()))
                .map(widget -> widget.getMessage().getString() + " " + widget.getRectangle() + " of " + frame)
                .collect(Collectors.joining(", "));
    }

    static void check(boolean right, String what) {
        if (!right) {
            throw new AssertionError("Not true: " + what);
        }
    }

    private static Stream<AbstractWidget> all(List<? extends GuiEventListener> children) {
        return children.stream()
                .flatMap(child -> Stream.concat(
                        child instanceof AbstractWidget widget ? Stream.of(widget) : Stream.empty(),
                        child instanceof ContainerEventHandler more ? all(more.children()) : Stream.empty()));
    }
}
