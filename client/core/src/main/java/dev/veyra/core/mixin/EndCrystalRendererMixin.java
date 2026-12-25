// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.entity.state.EndCrystalRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EndCrystalRenderer.class)
abstract class EndCrystalRendererMixin {
    @WrapOperation(
            method =
                    "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/resources/Identifier;III)V"))
    private void veyra$crystal(
            SubmitNodeCollector to,
            Model<?> model,
            Object state,
            PoseStack pose,
            Identifier texture,
            int light,
            int overlay,
            int outline,
            Operation<Void> submit) {
        if (!Modules.CRYSTALS.on() || !(state instanceof EndCrystalRenderState crystal)) {
            submit.call(to, model, state, pose, texture, light, overlay, outline);
            return;
        }
        // Back from the size of the game's own model.
        pose.translate(0, 0.5F, 0);
        pose.scale(0.5F, 0.5F, 0.5F);
        Modules.CRYSTALS.submit(crystal, pose, to);
    }
}
