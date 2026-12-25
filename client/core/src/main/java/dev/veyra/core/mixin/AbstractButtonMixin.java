// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.veyra.core.menu.Quiet;
import dev.veyra.core.menu.Skin;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Motion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractButton.class)
abstract class AbstractButtonMixin extends AbstractWidget.WithInactiveMessage implements Quiet {
    @Unique
    private final Motion veyra$over = new Motion(120, false);

    @Unique
    private boolean veyra$quiet;

    /** The button's words, and the same ones in the dark colour for a light button. */
    @Unique
    private @Nullable Component veyra$words;

    @Unique
    private @Nullable Component veyra$dark;

    private AbstractButtonMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    public void veyra$quiet() {
        veyra$quiet = true;
    }

    @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
    private void veyra$draw(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (!Skin.on()) {
            return;
        }
        info.cancel();
        veyra$over.go(active && isHovered());
        boolean chosen =
                isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        Skin.button(
                graphics,
                getX(),
                getY(),
                getWidth(),
                getHeight(),
                active,
                Skin.main(getMessage()),
                veyra$quiet,
                chosen,
                veyra$over.smooth(),
                alpha);
    }

    @WrapMethod(method = "extractDefaultLabel")
    private void veyra$strong(ActiveTextCollector output, Operation<Void> draw) {
        boolean before = Skin.strong(Skin.on());
        try {
            draw.call(output);
        } finally {
            Skin.strong(before);
        }
    }

    @ModifyExpressionValue(
            method = "extractDefaultLabel",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/AbstractButton;getMessage()Lnet/minecraft/network/chat/Component;"))
    private Component veyra$dark(Component words) {
        if (!Skin.on() || !active || !Skin.main(words)) {
            return words;
        }
        if (words != veyra$words) {
            veyra$words = words;
            veyra$dark = words.copy().withColor(Colors.BACKGROUND & 0xFFFFFF);
        }
        return veyra$dark;
    }
}
