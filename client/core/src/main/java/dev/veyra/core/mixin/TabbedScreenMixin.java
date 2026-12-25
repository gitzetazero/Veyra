// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.debug.DebugEnvironmentAttributeOptionsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** These take the height of their title from where the tabs end, which already counts the space above the window. */
@Mixin({CreateWorldScreen.class, StatsScreen.class, DebugEnvironmentAttributeOptionsScreen.class})
abstract class TabbedScreenMixin {
    @ModifyArg(
            method = "repositionElements",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;setHeaderHeight(I)V"))
    private int veyra$onlyTheTabs(int height) {
        return height - Skin.tabInset();
    }
}
