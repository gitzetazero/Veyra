// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.Named;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The window is called VEYRA, wherever the player is. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
    private void veyra$title(CallbackInfoReturnable<String> title) {
        title.setReturnValue(Named.whole());
    }
}
