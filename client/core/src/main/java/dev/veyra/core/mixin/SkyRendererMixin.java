// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.visual.Daylight;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void veyra$sky(SkyRenderState state, RenderPass renderPass, Vector4f fogColor, CallbackInfo info) {
        if (Modules.SKY.on() && state.skybox == DimensionType.Skybox.OVERWORLD) {
            Modules.SKY.draw(renderPass);
            info.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void veyra$sun(ClientLevel level, float partial, Camera camera, SkyRenderState state, CallbackInfo info) {
        Daylight.take(state);
    }
}
