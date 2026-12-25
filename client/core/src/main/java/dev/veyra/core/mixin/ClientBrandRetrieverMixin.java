// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import net.minecraft.client.ClientBrandRetriever;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What the client says that it is to every server, and where to find it. */
@Mixin(ClientBrandRetriever.class)
abstract class ClientBrandRetrieverMixin {
    @Inject(method = "getClientModName", at = @At("HEAD"), cancellable = true)
    private static void veyra$brand(CallbackInfoReturnable<String> name) {
        name.setReturnValue("github.com/gitzetazero/Veyra");
    }
}
