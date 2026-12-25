// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import dev.veyra.core.menu.Quiet;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Logo;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.component.ResolvableProfile;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
    /** Height of the rows of buttons, and of the logo. */
    @Unique
    private static final int veyra$ROW = 24;

    @Unique
    private static final int veyra$LOGO = 34;

    @Unique
    private static final int veyra$FACE = 14;

    @Unique
    private @Nullable ResolvableProfile veyra$player;

    private TitleScreenMixin(Component title) {
        super(title);
    }

    /** Options and quit come right after the ways to play, and the small buttons are last. */
    @Inject(method = "init", at = @At("RETURN"))
    private void veyra$arrange(CallbackInfo info) {
        GameProfile profile = minecraft.getGameProfile();
        veyra$player = ResolvableProfile.createResolved(profile);
        for (GuiEventListener child : children()) {
            if (!(child instanceof AbstractWidget widget) || !(child instanceof Quiet quiet)) {
                continue;
            }
            String key = widget.getMessage().getContents() instanceof TranslatableContents words ? words.getKey() : "";
            boolean row = key.equals("menu.options") || key.equals("menu.quit");
            if (row || child instanceof SpriteIconButton) {
                quiet.veyra$quiet();
                widget.setY(widget.getY() + (row ? -veyra$ROW : veyra$ROW));
            }
        }
    }

    @Inject(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/screens/TitleScreen;extractPanorama(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
                            shift = At.Shift.AFTER))
    private void veyra$dim(GuiGraphicsExtractor graphics, CallbackInfo info) {
        graphics.fill(0, 0, width, height, Colors.DIM);
    }

    @WrapOperation(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"))
    private void veyra$logo(
            LogoRenderer logo, GuiGraphicsExtractor graphics, int wide, float visible, Operation<Void> draw) {
        int buttons = height / 4 + 48;
        Logo.draw(graphics, width / 2, buttons / 2 + 6, veyra$LOGO, visible);
        String name = minecraft.getUser().getName();
        int right = width - 10 - veyra$FACE;
        if (veyra$player != null && visible == 1) {
            PlayerFaceExtractor.extractRenderState(graphics, veyra$player, right, 9, veyra$FACE);
            graphics.text(font, name, right - 5 - font.width(name), 12, Colors.TEXT);
        }
    }

    /** VEYRA's logo goes without the yellow joke. */
    @WrapOperation(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
    private void veyra$noSplash(
            SplashRenderer splash,
            GuiGraphicsExtractor graphics,
            int wide,
            Font letters,
            float visible,
            Operation<Void> draw) {}
}
