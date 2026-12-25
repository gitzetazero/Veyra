// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.veyra.core.menu.Framed;
import dev.veyra.core.menu.Skin;
import dev.veyra.core.screen.ModulesScreen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The pause menu is a window in the middle, with the modules in it. */
@Mixin(PauseScreen.class)
abstract class PauseScreenMixin extends Screen {
    @Unique
    private static final int veyra$SIDE = 12;

    @Unique
    private static final int veyra$TITLE = 30;

    @Shadow
    @Final
    private boolean showPauseMenu;

    private PauseScreenMixin(Component title) {
        super(title);
    }

    @ModifyArg(
            method = "createPauseMenu",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/layouts/LayoutSettings;paddingTop(I)Lnet/minecraft/client/gui/layouts/LayoutSettings;"))
    private int veyra$titleSpace(int space) {
        return veyra$TITLE - veyra$SIDE;
    }

    @ModifyArg(
            method = "createPauseMenu",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/layouts/FrameLayout;alignInRectangle(Lnet/minecraft/client/gui/layouts/LayoutElement;IIIIFF)V"),
            index = 6)
    private float veyra$middle(float place) {
        return 0.5F;
    }

    @Inject(
            method = "createPauseMenu",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;ILnet/minecraft/client/gui/layouts/LayoutSettings;)Lnet/minecraft/client/gui/layouts/LayoutElement;",
                            ordinal = 0,
                            shift = At.Shift.AFTER))
    private void veyra$modules(CallbackInfo info, @Local GridLayout.RowHelper helper) {
        helper.addChild(
                Button.builder(
                                Component.translatable("veyra.modules"),
                                button -> minecraft.gui.setScreen(new ModulesScreen(this)))
                        .width(204)
                        .build(),
                2);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void veyra$frame(CallbackInfo info) {
        if (!showPauseMenu) {
            return;
        }
        int left = width;
        int top = height;
        int right = 0;
        int bottom = 0;
        StringWidget name = null;
        for (GuiEventListener child : children()) {
            if (child instanceof StringWidget words) {
                name = words;
            } else if (child instanceof AbstractWidget widget) {
                left = Math.min(left, widget.getX());
                top = Math.min(top, widget.getY());
                right = Math.max(right, widget.getX() + widget.getWidth());
                bottom = Math.max(bottom, widget.getY() + widget.getHeight());
            }
        }
        left -= veyra$SIDE;
        top -= veyra$TITLE;
        ((Framed) this)
                .veyra$frame(new ScreenRectangle(left, top, right + veyra$SIDE - left, bottom + veyra$SIDE - top));
        if (name != null) {
            name.setMessage(Skin.title(title));
            name.setWidth(font.width(name.getMessage()));
            name.setPosition(left + veyra$SIDE + 13, top + 11);
        }
    }
}
