// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.menu.Framed;
import dev.veyra.core.menu.Opening;
import dev.veyra.core.menu.Skin;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.ui.Scene;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game's menus are drawn and arranged with VEYRA's look. */
@Mixin(Screen.class)
abstract class ScreenMixin implements Framed {
    @Unique
    private static final int veyra$AIR = 6;

    @Unique
    private final Set<AbstractWidget> veyra$guests = new HashSet<>();

    @Unique
    private @Nullable ScreenRectangle veyra$frame;

    /** Where this menu is drawn, while it moves. */
    @Unique
    private @Nullable Matrix3x2f veyra$place;

    @Shadow
    public abstract List<? extends GuiEventListener> children();

    @Override
    public @Nullable ScreenRectangle veyra$frame() {
        return veyra$frame;
    }

    @Override
    public void veyra$frame(@Nullable ScreenRectangle frame) {
        veyra$frame = frame;
    }

    /** What others add to a menu counts from the corner of the screen: it goes to the corner of the window. */
    @Unique
    private void veyra$welcome() {
        if (veyra$frame == null || !Skin.framed((Screen) (Object) this)) {
            return;
        }
        int right = veyra$frame.right() - veyra$AIR;
        for (GuiEventListener child : children()) {
            if (!(child instanceof AbstractWidget widget) || widget instanceof AbstractScrollArea) {
                continue;
            }
            if (!veyra$guests.contains(widget) && veyra$frame.top() > widget.getY()) {
                veyra$guests.add(widget);
            }
            if (veyra$guests.contains(widget)) {
                right -= widget.getWidth();
                widget.setPosition(right, veyra$frame.top() + veyra$AIR);
                right -= veyra$AIR;
            }
        }
    }

    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    private void veyra$draw(GuiGraphicsExtractor graphics, Operation<Void> draw) {
        Screen screen = (Screen) (Object) this;
        Screen before = Skin.draw(screen);
        boolean moves = Modules.WINDOWS.on() && screen instanceof AbstractContainerScreen<?>;
        veyra$place = moves ? new Matrix3x2f(graphics.pose()) : null;
        graphics.pose().pushMatrix();
        try {
            if (moves) {
                Modules.WINDOWS.move(graphics, screen);
            }
            draw.call(graphics);
        } finally {
            graphics.pose().popMatrix();
            Skin.leave(before);
        }
        Modules.PULSE.draw(graphics);
    }

    /** What makes the world darker stays still while a chest arrives. */
    @WrapMethod(method = "extractTransparentBackground")
    private void veyra$still(GuiGraphicsExtractor graphics, Operation<Void> draw) {
        if (veyra$place == null) {
            draw.call(graphics);
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().set(veyra$place);
        try {
            draw.call(graphics);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void veyra$closed(CallbackInfo info) {
        Modules.WINDOWS.closed();
    }

    @WrapOperation(
            method = "extractRenderStateWithTooltipAndSubtitles",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void veyra$arrive(Screen screen, GuiGraphicsExtractor graphics, Operation<Void> draw) {
        if (Skin.on() && !(screen instanceof TitleScreen)) {
            Opening.contents(graphics, () -> draw.call(screen, graphics));
        } else {
            draw.call(screen, graphics);
        }
    }

    /** VEYRA's own place is behind every menu that is not in a world. */
    @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
    private void veyra$scene(GuiGraphicsExtractor graphics, CallbackInfo info) {
        Screen screen = (Screen) (Object) this;
        Scene.move();
        if (!Modules.BACKDROP.draw(graphics, screen.width, screen.height)) {
            Scene.draw(graphics, screen.width, screen.height);
        }
        info.cancel();
    }

    @WrapMethod(method = {"init(II)V", "resize"})
    private void veyra$arrange(int width, int height, Operation<Void> arrange) {
        Screen before = Skin.enter((Screen) (Object) this);
        try {
            arrange.call(width, height);
            veyra$welcome();
        } finally {
            Skin.leave(before);
        }
    }

    @WrapMethod(method = "rebuildWidgets")
    private void veyra$rebuild(Operation<Void> rebuild) {
        Screen before = Skin.enter((Screen) (Object) this);
        try {
            rebuild.call();
            veyra$welcome();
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
