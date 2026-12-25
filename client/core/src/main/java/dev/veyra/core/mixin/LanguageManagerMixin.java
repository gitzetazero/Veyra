// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.Tongue;
import java.util.List;
import net.minecraft.client.resources.language.LanguageManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(LanguageManager.class)
abstract class LanguageManagerMixin {
    @ModifyArg(
            method = "onResourceManagerReload",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/resources/language/ClientLanguage;loadFrom(Lnet/minecraft/server/packs/resources/ResourceManager;Ljava/util/List;Z)Lnet/minecraft/client/resources/language/ClientLanguage;"))
    private List<String> veyra$stack(List<String> codes) {
        return Tongue.stack(codes);
    }
}
