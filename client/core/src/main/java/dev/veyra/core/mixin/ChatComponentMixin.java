// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.modules.Modules;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    /** The height of a line of the chat. */
    private static final int VEYRA$LINE = 9;

    @Shadow
    @Final
    private List<GuiMessage> allMessages;

    @Shadow
    @Final
    private List<GuiMessage.Line> trimmedMessages;

    @ModifyVariable(
            method =
                    "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"),
            argsOnly = true)
    private Component veyra$dress(Component contents) {
        GuiMessage last = allMessages.isEmpty() ? null : allMessages.getFirst();
        if (Modules.TALK.same(contents, last == null ? null : last.content())) {
            allMessages.removeFirst();
            trimmedMessages.removeIf(line -> line.parent() == last);
        }
        return Modules.TALK.dress(contents);
    }

    @WrapOperation(
            method =
                    "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;updatePose(Ljava/util/function/Consumer;)V",
                            ordinal = 0))
    private void veyra$slide(
            ChatComponent.ChatGraphicsAccess graphics, Consumer<Matrix3x2f> move, Operation<Void> update) {
        float below = Modules.TALK.below();
        update.call(graphics, below == 0 ? move : move.andThen(pose -> pose.translate(0, below * VEYRA$LINE)));
    }

    @ModifyExpressionValue(
            method =
                    "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 1))
    private float veyra$back(float usual) {
        return Modules.TALK.dark(usual);
    }
}
