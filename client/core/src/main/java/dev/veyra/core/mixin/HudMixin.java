// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
abstract class HudMixin {
    /** Only the dark edges: the red that warns of the end of the world is still there. */
    @ModifyExpressionValue(
            method = "extractVignette",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Hud;vignetteBrightness:F"))
    private float veyra$edges(float usual) {
        return Modules.CLEAN.edges() ? 0 : usual;
    }
}
