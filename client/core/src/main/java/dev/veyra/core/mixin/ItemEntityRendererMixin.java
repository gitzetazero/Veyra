// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.visual.Loot;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
abstract class ItemEntityRendererMixin {
    @Inject(
            method =
                    "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
            at = @At("TAIL"))
    private void veyra$look(ItemEntity item, ItemEntityRenderState state, float partial, CallbackInfo info) {
        Modules.LOOT.look(item, state, partial);
    }

    @WrapOperation(
            method =
                    "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void veyra$put(
            PoseStack pose,
            float x,
            float y,
            float z,
            Operation<Void> move,
            @Local(argsOnly = true) ItemEntityRenderState state) {
        Loot.Way way = state.getData(Loot.WAY);
        if (way == null) {
            move.call(pose, x, y, z);
        } else {
            Modules.LOOT.put(pose, state, way);
        }
    }

    @WrapOperation(
            method =
                    "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V"))
    private void veyra$still(
            PoseStack pose,
            Axis axis,
            float angle,
            Operation<Void> turn,
            @Local(argsOnly = true) ItemEntityRenderState state) {
        if (state.getData(Loot.WAY) == null) {
            turn.call(pose, axis, angle);
        }
    }
}
