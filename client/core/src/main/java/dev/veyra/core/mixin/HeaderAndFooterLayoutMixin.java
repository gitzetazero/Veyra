// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.veyra.core.menu.Framed;
import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Most menus of the game have a title above, buttons below and something between them, from side to side of the screen.
 * With VEYRA they are a window in the middle.
 */
@Mixin(HeaderAndFooterLayout.class)
abstract class HeaderAndFooterLayoutMixin {
    /** Space at the sides of what a window holds. */
    @Unique
    private static final int veyra$SIDE = 14;

    /** More space for the bar of a list. */
    @Unique
    private static final int veyra$BAR = 6;

    /** Space above the title and below the buttons, besides what the game leaves. */
    @Unique
    private static final int veyra$EDGE = 4;

    /** Half the width of a window with tabs. */
    @Unique
    private static final int veyra$TABS = 200;

    /** Half the width of the two lists of packs, which the game puts in their place later. */
    @Unique
    private static final int veyra$PACKS = 215;

    @Shadow
    @Final
    private FrameLayout headerFrame;

    @Shadow
    @Final
    private FrameLayout footerFrame;

    @Shadow
    @Final
    private FrameLayout contentsFrame;

    @Shadow
    @Final
    private Screen screen;

    @Shadow
    private int headerHeight;

    @Shadow
    private int footerHeight;

    @Unique
    private int veyra$height = Skin.TALL;

    /** Half the width that the window needs, and whether it holds something that scrolls. */
    @Unique
    private int veyra$half;

    @Unique
    private boolean veyra$scrolls;

    @Shadow
    public abstract int getHeaderHeight();

    @Shadow
    public abstract int getFooterHeight();

    @ModifyReturnValue(
            method = {"getHeaderHeight", "getFooterHeight"},
            at = @At("RETURN"))
    private int veyra$fromTheEdge(int height) {
        return Skin.framed(screen) ? height + Skin.inset(screen, veyra$height) : height;
    }

    @Inject(method = "arrangeElements", at = @At("HEAD"), cancellable = true)
    private void veyra$arrange(CallbackInfo info) {
        if (!Skin.framed(screen)) {
            return;
        }
        info.cancel();
        contentsFrame.setMinWidth(screen.width);
        contentsFrame.arrangeElements();
        boolean[] empty = {true};
        headerFrame.visitWidgets(widget -> empty[0] = false);
        veyra$half = empty[0] ? veyra$TABS : 0;
        veyra$scrolls = empty[0];
        contentsFrame.visitWidgets(this::veyra$measure);
        if (screen instanceof PackSelectionScreen) {
            veyra$half = veyra$PACKS + veyra$SIDE;
        }
        veyra$height =
                veyra$scrolls ? Skin.TALL : headerHeight + contentsFrame.getHeight() + footerHeight + veyra$SIDE / 2;
        int inset = Skin.inset(screen, veyra$height);

        headerFrame.setMinWidth(screen.width);
        headerFrame.setMinHeight(headerHeight);
        headerFrame.arrangeElements();
        headerFrame.setPosition(0, inset);
        footerFrame.setMinWidth(screen.width);
        footerFrame.setMinHeight(footerHeight);
        footerFrame.arrangeElements();
        footerFrame.setPosition(0, screen.height - getFooterHeight());
        contentsFrame.setPosition(0, getHeaderHeight());

        headerFrame.visitWidgets(this::veyra$measure);
        footerFrame.visitWidgets(this::veyra$measure);
        int half = Math.min(veyra$half, screen.width / 2 - veyra$BAR);
        ((Framed) screen)
                .veyra$frame(new ScreenRectangle(
                        screen.width / 2 - half,
                        inset - veyra$EDGE,
                        2 * half,
                        screen.height - 2 * inset + 2 * veyra$EDGE));
        headerFrame.visitWidgets(widget -> {
            if (widget instanceof EditBox) {
                widget.setWidth(2 * (half - veyra$SIDE));
                widget.setX(screen.width / 2 - half + veyra$SIDE);
            }
            veyra$title(widget, screen.width / 2 - half + veyra$SIDE);
        });
    }

    @Unique
    private void veyra$measure(AbstractWidget widget) {
        int middle = screen.width / 2;
        if (widget instanceof AbstractScrollArea) {
            veyra$scrolls = true;
        }
        int half = widget instanceof AbstractSelectionList<?> list && list.getWidth() >= screen.width
                ? list.getRowWidth() / 2 + veyra$BAR
                : Math.max(middle - widget.getX(), widget.getX() + widget.getWidth() - middle);
        veyra$half = Math.max(veyra$half, half + veyra$SIDE);
    }

    /** The name of the screen goes on the left, as in the launcher. */
    @Unique
    private void veyra$title(AbstractWidget widget, int left) {
        if (!(widget instanceof StringWidget)
                || !widget.getMessage().getString().equals(screen.getTitle().getString())) {
            return;
        }
        Component name = Skin.title(screen.getTitle());
        widget.setMessage(name);
        widget.setWidth(screen.getFont().width(name));
        widget.setX(left);
    }
}
