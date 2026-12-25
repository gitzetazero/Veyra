// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TntRenderer.class)
abstract class TntRendererMixin {
    @Inject(
            method =
                    "submit(Lnet/minecraft/client/renderer/entity/state/TntRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("TAIL"))
    private void veyra$left(
            TntRenderState state, PoseStack pose, SubmitNodeCollector to, CameraRenderState camera, CallbackInfo info) {
        if (Modules.FUSE.on()) {
            Modules.FUSE.label(state, pose, to, camera);
        }
    }
}
