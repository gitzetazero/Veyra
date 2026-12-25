// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Tabs go at the top of the window and not at the top of the screen. */
@Mixin(MenuTabBar.class)
abstract class MenuTabBarMixin {
    @ModifyArg(
            method = "arrangeElements",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/FrameLayout;setY(I)V"))
    private int veyra$inside(int y) {
        return y + Skin.tabInset();
    }
}
