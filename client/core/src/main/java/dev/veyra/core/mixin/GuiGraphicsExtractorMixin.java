// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.menu.Skin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws VEYRA's shapes in place of the pictures that the game's menus are made of. */
@Mixin(GuiGraphicsExtractor.class)
abstract class GuiGraphicsExtractorMixin {
    @Inject(
            method = "blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
            at = @At("HEAD"),
            cancellable = true)
    private void veyra$replace(
            GuiPipeline pipeline,
            Identifier picture,
            int x,
            int y,
            int width,
            int height,
            int color,
            CallbackInfo info) {
        if (Skin.on() && Skin.replace((GuiGraphicsExtractor) (Object) this, picture, x, y, width, height, color)) {
            info.cancel();
        }
    }

    @Inject(
            method = "blit(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIIII)V",
            at = @At("HEAD"),
            cancellable = true)
    private void veyra$hide(
            GuiPipeline pipeline,
            Identifier picture,
            int x,
            int y,
            float u,
            float v,
            int width,
            int height,
            int sourceWidth,
            int sourceHeight,
            int pictureWidth,
            int pictureHeight,
            int color,
            CallbackInfo info) {
        if (Skin.on() && Skin.hide((GuiGraphicsExtractor) (Object) this, picture, y)) {
            info.cancel();
        }
    }
}
