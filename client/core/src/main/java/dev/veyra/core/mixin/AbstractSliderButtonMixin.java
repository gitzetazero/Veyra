// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;

/** The same letters as in buttons. */
@Mixin(AbstractSliderButton.class)
abstract class AbstractSliderButtonMixin {
    @WrapMethod(method = "extractWidgetRenderState")
    private void veyra$strong(GuiGraphicsExtractor graphics, Operation<Void> draw) {
        boolean before = Skin.strong(Skin.on());
        try {
            draw.call(graphics);
        } finally {
            Skin.strong(before);
        }
    }
}
