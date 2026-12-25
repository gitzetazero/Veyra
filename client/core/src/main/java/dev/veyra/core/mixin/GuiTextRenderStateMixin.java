// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.veyra.core.menu.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game chooses the letters of a text after the menu has been drawn, so the text remembers where it came from. */
@Mixin(GuiTextRenderState.class)
abstract class GuiTextRenderStateMixin {
    @Shadow
    @Final
    @Mutable
    private boolean dropShadow;

    @Shadow
    private Font.@Nullable PreparedText preparedText;

    @Unique
    private boolean veyra$menu;

    @Unique
    private boolean veyra$strong;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void veyra$remember(CallbackInfo info) {
        veyra$menu = Skin.on();
        veyra$strong = Skin.strong();
        if (veyra$menu) {
            dropShadow = false;
        }
    }

    @WrapMethod(method = "ensurePrepared")
    private Font.PreparedText veyra$prepare(Operation<Font.PreparedText> prepare) {
        Screen screen = Minecraft.getInstance().gui.screen();
        if (preparedText != null || !veyra$menu || screen == null) {
            return prepare.call();
        }
        Screen before = Skin.enter(screen);
        boolean thin = Skin.strong(veyra$strong);
        try {
            return prepare.call();
        } finally {
            Skin.strong(thin);
            Skin.leave(before);
        }
    }
}
