// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.veyra.core.menu.Framed;
import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game's menus are drawn and arranged with VEYRA's look. */
@Mixin(Screen.class)
abstract class ScreenMixin implements Framed {
    @Unique
    private @Nullable ScreenRectangle veyra$frame;

    @Override
    public @Nullable ScreenRectangle veyra$frame() {
        return veyra$frame;
    }

    @Override
    public void veyra$frame(@Nullable ScreenRectangle frame) {
        veyra$frame = frame;
    }

    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    private void veyra$draw(GuiGraphicsExtractor graphics, Operation<Void> draw) {
        Screen before = Skin.enter((Screen) (Object) this);
        try {
            draw.call(graphics);
        } finally {
            Skin.leave(before);
        }
    }

    @WrapMethod(method = {"init(II)V", "resize"})
    private void veyra$arrange(int width, int height, Operation<Void> arrange) {
        Screen before = Skin.enter((Screen) (Object) this);
        try {
            arrange.call(width, height);
        } finally {
            Skin.leave(before);
        }
    }

    @WrapMethod(method = "rebuildWidgets")
    private void veyra$rebuild(Operation<Void> rebuild) {
        Screen before = Skin.enter((Screen) (Object) this);
        try {
            rebuild.call();
        } finally {
            Skin.leave(before);
        }
    }

    @Inject(
            method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V",
            at = @At("HEAD"),
            cancellable = true)
    private void veyra$backdrop(GuiGraphicsExtractor graphics, int x, int y, int width, int height, CallbackInfo info) {
        if (Skin.on()) {
            Skin.backdrop(graphics, (Screen) (Object) this);
            info.cancel();
        }
    }
}
