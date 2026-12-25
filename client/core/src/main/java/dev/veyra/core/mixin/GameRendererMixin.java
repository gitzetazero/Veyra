// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.visual.Lens;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow
    public abstract RenderTarget mainRenderTarget();

    @Inject(
            method = "renderLevel",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
    private void veyra$world(CallbackInfo info, @Local CameraRenderState camera) {
        Lens.world(mainRenderTarget(), camera);
    }

    @Inject(
            method = "render3dHud",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submit(FLnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/CameraRenderState;Z)V"))
    private void veyra$hands(
            CallbackInfo info, @Local GpuTextureView depth, @Local(argsOnly = true) CameraRenderState camera) {
        Lens.hands(mainRenderTarget(), depth, camera);
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void veyra$last(CallbackInfo info) {
        Lens.last(mainRenderTarget());
    }

    @ModifyExpressionValue(
            method = "bobHurt",
            at =
                    @At(
                            value = "FIELD",
                            target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"))
    private double veyra$still(double usual) {
        return Modules.CLEAN.shake() ? 0 : usual;
    }
}
