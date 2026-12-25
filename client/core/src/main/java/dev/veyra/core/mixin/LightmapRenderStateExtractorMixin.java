// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.modules.Modules;
import dev.veyra.core.visual.Daylight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void veyra$light(LightmapRenderState state, float partial, CallbackInfo info) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!state.needsUpdate || player == null) {
            return;
        }
        if (Modules.TONE.on()) {
            Modules.TONE.light(state);
        }
        // The dark that something in the game brings stays.
        if (Modules.BRIGHT.on() && !player.hasEffect(MobEffects.DARKNESS) && !player.hasEffect(MobEffects.BLINDNESS)) {
            Modules.BRIGHT.light(state);
        }
        Daylight.take(state);
    }
}
