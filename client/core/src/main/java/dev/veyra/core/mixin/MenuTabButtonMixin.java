// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Without the game's pictures there is no reason for the chosen tab to be higher than the others. */
@Mixin(MenuTabBar.MenuTabButton.class)
abstract class MenuTabButtonMixin {
    @ModifyExpressionValue(
            method = "extractLabel",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/tabs/MenuTabBar$MenuTabButton;isSelected()Z"))
    private boolean veyra$level(boolean selected) {
        return selected || Skin.on();
    }
}
