// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.Named;
import dev.veyra.core.menu.Opening;
import dev.veyra.core.menu.Quiet;
import dev.veyra.core.menu.Stage;
import dev.veyra.core.screen.Chip;
import dev.veyra.core.ui.Logo;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.ui.Scene;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
    /** Height of the rows of buttons, and of the logo. */
    @Unique
    private static final int veyra$ROW = 24;

    @Unique
    private static final int veyra$LOGO = 34;

    /** When this screen was seen, and whether it was the first time that the game showed it. */
    @Unique
    private long veyra$since;

    @Unique
    private boolean veyra$first;

    @Unique
    private long veyra$millis;

    private TitleScreenMixin(Component title) {
        super(title);
    }

    /** Options and quit come right after the ways to play, and the small buttons are last. */
    @Inject(method = "init", at = @At("RETURN"))
    private void veyra$arrange(CallbackInfo info) {
        addRenderableWidget(Chip.corner(this));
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

    /** The buttons arrive one after another, and the player comes beside them once it is seen. */
    @WrapOperation(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void veyra$arrive(TitleScreen screen, GuiGraphicsExtractor graphics, Operation<Void> draw) {
        long now = Util.getMillis();
        if (veyra$since == 0) {
            veyra$since = now;
            veyra$first = Scene.since() < 300;
        }
        // Behind the game's loading screen nothing has started yet.
        long millis = Scene.since() == 0 ? 0 : now - veyra$since;
        if (Scene.since() == 0) {
            veyra$since = 0;
        }
        veyra$millis = veyra$first || Scene.since() == 0 ? millis : millis + 60_000;
        if (Scene.since() != 0) {
            Stage.draw(graphics, width, height);
        }
        int place = 0;
        for (GuiEventListener child : children()) {
            if (!(child instanceof AbstractWidget widget)) {
                continue;
            }
            long start = veyra$first ? 1000 + place * 80L : place * 22L;
            float in = Motion.ease((millis - start) / (veyra$first ? 560F : 260F));
            place++;
            widget.setAlpha(1);
            if (in > 0) {
                Opening.part(graphics, in, (1 - in) * 14, () -> widget.extractRenderState(graphics));
            }
        }
    }

    @Inject(method = "added", at = @At("HEAD"))
    private void veyra$again(CallbackInfo info) {
        veyra$since = 0;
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
        Logo.draw(graphics, width / 2, buttons / 2 + 6, veyra$LOGO, veyra$millis - 250);
    }

    /** What is played and with which version, in the corner. */
    @ModifyArg(
            method = "extractRenderState",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"))
    private String veyra$version(String game) {
        return Named.whole();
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
