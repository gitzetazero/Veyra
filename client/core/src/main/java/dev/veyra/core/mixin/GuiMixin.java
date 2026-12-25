// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Menus measure some of their words on each tick. */
@Mixin(Gui.class)
abstract class GuiMixin {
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
