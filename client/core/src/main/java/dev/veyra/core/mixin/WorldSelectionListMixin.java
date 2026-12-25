// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Worlds are as wide as the buttons below them. */
@Mixin(WorldSelectionList.class)
abstract class WorldSelectionListMixin {
    @ModifyReturnValue(method = "getRowWidth", at = @At("RETURN"))
    private int veyra$wide(int width) {
        return 312;
    }
}
