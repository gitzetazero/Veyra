// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.mojang.serialization.MapCodec;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.visual.Swords;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemTintSources.class)
abstract class ItemTintSourcesMixin {
    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void veyra$tint(WritableRegistry<MapCodec<? extends ItemTintSource>> registry, CallbackInfo info) {
        Registry.register(registry, VeyraClient.id("tint"), Swords.Own.CODEC);
    }
}
