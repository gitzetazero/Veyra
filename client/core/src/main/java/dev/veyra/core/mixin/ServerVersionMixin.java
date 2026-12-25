// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.OldServers;
import dev.veyra.core.screen.Versions;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Each server of the list may have its own version. This comes before {@link SmallScreenMixin} places everything. */
@Mixin(value = ManageServerScreen.class, priority = 900)
abstract class ServerVersionMixin extends Screen {
    @Shadow
    @Final
    private ServerData serverData;

    @Shadow
    private EditBox nameEdit;

    @Shadow
    private EditBox ipEdit;

    private ServerVersionMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void veyra$version(CallbackInfo info) {
        if (!OldServers.here()) {
            return;
        }
        Component name = Component.translatable("veyra.version.of", Versions.name(OldServers.chosen(serverData)));
        int top = height / 4 + 96;
        for (var child : children()) {
            if (child instanceof Button button && button.getY() > top) {
                button.setY(button.getY() + 12);
            }
        }
        addRenderableWidget(Button.builder(name, button -> {
                    // What has been written so far is still there after choosing.
                    serverData.name = nameEdit.getValue();
                    serverData.ip = ipEdit.getValue();
                    minecraft.gui.setScreen(new Versions(this, serverData));
                })
                .bounds(width / 2 - 100, top, 200, 20)
                .build());
    }
}
