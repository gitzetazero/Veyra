// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    /** Counts the clicks. It only looks: what the game does with them stays the same. */
    @Inject(method = "onButton", at = @At("HEAD"))
    private void veyra$count(long window, MouseButtonInfo button, int action, CallbackInfo info) {
        if (action == 1 && Modules.PULSE.on() && minecraft.gui.screen() != null) {
            Modules.PULSE.click(minecraft);
        }
        if (action != 1 || !Modules.CLICKS.on() || minecraft.gui.screen() != null) {
            return;
        }
        if (button.isLeftMouse()) {
            Modules.CLICKS.left();
        } else if (button.isRightMouse()) {
            Modules.CLICKS.right();
        }
    }

    /** While it looks closer, the wheel says how much. */
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void veyra$closer(long window, double x, double y, CallbackInfo info) {
        if (minecraft.gui.screen() == null && Modules.ZOOM.scroll(y)) {
            info.cancel();
        }
    }

    /** Turning is as much slower as the view is closer. */
    @WrapOperation(
            method = "turnPlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void veyra$slower(LocalPlayer player, double x, double y, Operation<Void> turn) {
        float view = Modules.ZOOM.view();
        turn.call(player, x * view, y * view);
    }
}
