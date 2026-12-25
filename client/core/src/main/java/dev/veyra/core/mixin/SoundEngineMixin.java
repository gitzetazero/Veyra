// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.modules.Modules;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @Inject(method = "play", at = @At("HEAD"), cancellable = true)
    private void veyra$quiet(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> info) {
        if (Modules.QUIET.hides(sound.getIdentifier())) {
            info.setReturnValue(SoundEngine.PlayResult.NOT_STARTED);
        }
    }
}
