// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.modules.Modules;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
abstract class ScreenEffectRendererMixin {
    @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true)
    private static void veyra$water(CallbackInfo info) {
        if (Modules.CLEAN.water()) {
            info.cancel();
        }
    }

    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
    private static void veyra$fire(CallbackInfo info) {
        if (Modules.CLEAN.fire()) {
            info.cancel();
        }
    }

    @Inject(method = "renderItemActivationAnimation", at = @At("HEAD"), cancellable = true)
    private void veyra$totem(CallbackInfo info) {
        if (Modules.CLEAN.totem()) {
            info.cancel();
        }
    }
}
