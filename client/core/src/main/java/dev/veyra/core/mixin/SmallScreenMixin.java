// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.menu.Framed;
import dev.veyra.core.menu.Skin;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Screens that place each thing by themselves, from the top. With VEYRA they are a window in the middle. */
@Mixin({DirectJoinServerScreen.class, EditWorldScreen.class, ManageServerScreen.class})
abstract class SmallScreenMixin extends Screen {
    @Unique
    private static final int veyra$SIDE = 14;

    /** Space for the title, and for the words above the first field. */
    @Unique
    private static final int veyra$TITLE = 42;

    /** The most space between two things: what the words above a field need. */
    @Unique
    private static final int veyra$GAP = 20;

    /** How much lower everything is than where the game puts it. */
    @Unique
    private int veyra$lower;

    private SmallScreenMixin(Component title) {
        super(title);
    }

    @Inject(
            method = {"init", "repositionElements"},
            at = @At("RETURN"))
    private void veyra$centre(CallbackInfo info) {
        int top = height;
        int bottom = 0;
        int half = 0;
        veyra$gather();
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget && !veyra$guest(widget)) {
                top = Math.min(top, widget.getY());
                bottom = Math.max(bottom, widget.getY() + widget.getHeight());
                half = Math.max(half, width / 2 - widget.getX());
            }
        }
        int high = veyra$TITLE + bottom - top + veyra$SIDE;
        int start = Math.max(0, (height - high) / 2);
        veyra$lower = start + veyra$TITLE - top;
        half += veyra$SIDE;
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget) {
                if (veyra$guest(widget)) {
                    widget.setPosition(width / 2 + half - widget.getWidth() - 6, start + 6);
                } else {
                    widget.setY(widget.getY() + veyra$lower);
                }
            }
        }
        ((Framed) this).veyra$frame(new ScreenRectangle(width / 2 - half, start, 2 * half, high));
    }

    /** What others add in the corner of the screen, over everything of the game. */
    @Unique
    private boolean veyra$guest(AbstractWidget widget) {
        return widget.getY() < veyra$GAP && widget.getX() > width / 2;
    }

    /** Takes out the big gaps that the game leaves between some buttons. */
    @Unique
    private void veyra$gather() {
        List<AbstractWidget> widgets = children().stream()
                .filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast)
                .filter(widget -> !veyra$guest(widget))
                .sorted(Comparator.comparingInt(AbstractWidget::getY))
                .toList();
        int up = 0;
        int end = height;
        for (AbstractWidget widget : widgets) {
            int y = widget.getY();
            up += Math.max(0, y - end - veyra$GAP);
            end = y + widget.getHeight();
            widget.setY(y - up);
        }
    }

    @ModifyArg(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
            index = 1)
    private Component veyra$thick(Component name) {
        return Skin.title(name);
    }

    @ModifyArg(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;centeredText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
            index = 3)
    private int veyra$title(int y) {
        ScreenRectangle frame = ((Framed) this).veyra$frame();
        return frame == null ? y : frame.top() + 11;
    }

    @ModifyArg(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
            index = 3,
            require = 0)
    private int veyra$words(int y) {
        return y + veyra$lower;
    }
}
