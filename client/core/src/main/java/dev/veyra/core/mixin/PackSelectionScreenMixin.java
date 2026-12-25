// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.menu.Framed;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The two lists of packs stay inside the window, also when the screen is narrow. */
@Mixin(PackSelectionScreen.class)
abstract class PackSelectionScreenMixin {
    @Unique
    private static final int veyra$WIDTH = 200;

    @Unique
    private static final int veyra$EDGE = 4;

    @Shadow
    private @Nullable TransferableSelectionList availablePackList;

    @Shadow
    private @Nullable TransferableSelectionList selectedPackList;

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void veyra$inside(CallbackInfo info) {
        ScreenRectangle frame = ((Framed) this).veyra$frame();
        if (frame == null || availablePackList == null || selectedPackList == null) {
            return;
        }
        int half = frame.width() / 2 - veyra$EDGE;
        int width = Math.min(veyra$WIDTH, half - veyra$EDGE);
        int middle = frame.left() + frame.width() / 2;
        int gap = Math.min(15, half - width);
        veyra$place(availablePackList, width, middle - gap - width);
        veyra$place(selectedPackList, width, middle + gap);
    }

    @Unique
    private static void veyra$place(TransferableSelectionList list, int width, int x) {
        list.updateSizeAndPosition(width, list.getHeight(), x, list.getY());
    }
}
