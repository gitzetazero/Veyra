// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.menu.Skin;
import dev.veyra.core.screen.Languages;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class GuiMixin {
    /** VEYRA has its own place to choose the language. */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private @Nullable Screen veyra$languages(@Nullable Screen next) {
        return next instanceof LanguageSelectScreen game
                ? new Languages(((OptionsSubScreenAccessor) game).veyra$before())
                : next;
    }

    /** Menus measure some of their words on each tick. */
    @WrapOperation(
            method = "*",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;tick()V"))
    private void veyra$tick(Screen screen, Operation<Void> tick) {
        Screen before = Skin.enter(screen);
        try {
            tick.call(screen);
        } finally {
            Skin.leave(before);
        }
    }
}
