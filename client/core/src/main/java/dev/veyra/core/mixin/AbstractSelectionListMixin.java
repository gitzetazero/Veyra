// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.menu.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.layouts.LayoutElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSelectionList.class)
abstract class AbstractSelectionListMixin {
    @Inject(method = "extractSelection", at = @At("HEAD"), cancellable = true)
    private void veyra$row(GuiGraphicsExtractor graphics, @Coerce LayoutElement entry, int color, CallbackInfo info) {
        if (!Skin.on()) {
            return;
        }
        boolean selected = ((AbstractSelectionList<?>) (Object) this).getSelected() == entry;
        // The game uses white only for the list that the keyboard is on.
        boolean keyboard =
                color == -1 && Minecraft.getInstance().getLastInputType().isKeyboard();
        Skin.row(graphics, entry.getX(), entry.getY(), entry.getWidth(), entry.getHeight(), selected, keyboard);
        info.cancel();
    }
}
