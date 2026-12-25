// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.visual.Lens;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void veyra$shield(
            CallbackInfo info, @Local(argsOnly = true) InteractionHand hand, @Local(argsOnly = true) ItemStack item) {
        if (hand == InteractionHand.OFF_HAND
                && item.getItem() instanceof ShieldItem
                && Modules.OLD_BLOCK.hidesShield()) {
            info.cancel();
        }
    }

    @Inject(
            method = "submitArmWithItem",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
                            ordinal = 0,
                            shift = At.Shift.AFTER))
    private void veyra$move(CallbackInfo info, @Local(argsOnly = true) PoseStack pose, @Local HumanoidArm arm) {
        if (Modules.HAND.on()) {
            Modules.HAND.move(pose, arm == HumanoidArm.RIGHT ? 1 : -1);
        }
    }

    @Inject(
            method = "submitArmWithItem",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void veyra$hold(
            CallbackInfo info,
            @Local(argsOnly = true) InteractionHand hand,
            @Local(argsOnly = true) PoseStack pose,
            @Local HumanoidArm arm) {
        if (hand == InteractionHand.MAIN_HAND && (Modules.BLADE.on() || Modules.HAND_FIRE.on())) {
            Lens.hold(pose.last().pose(), arm == HumanoidArm.RIGHT ? 1 : -1);
        }
    }

    @Inject(method = "applyItemSwingAnimation", at = @At("HEAD"), cancellable = true)
    private void veyra$block(
            InteractionHand hand,
            float gone,
            PoseStack pose,
            LivingEntity.@Nullable SwingDescription swing,
            int way,
            HumanoidArm arm,
            CallbackInfo info) {
        if (hand == InteractionHand.MAIN_HAND && Modules.OLD_BLOCK.blocks()) {
            Modules.OLD_BLOCK.move(pose, gone, way);
            info.cancel();
        }
    }

    @Inject(method = "swingArmWithItem", at = @At("HEAD"), cancellable = true)
    private void veyra$swing(float gone, PoseStack pose, int way, HumanoidArm arm, CallbackInfo info) {
        if (Modules.SWING.on()) {
            Modules.SWING.move(pose, gone, way);
            info.cancel();
        }
    }
}
