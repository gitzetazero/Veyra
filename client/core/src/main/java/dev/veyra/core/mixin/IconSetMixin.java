// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.mojang.blaze3d.platform.IconSet;
import dev.veyra.core.VeyraClient;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The window has VEYRA's icon, which `tools/icon.mjs` draws. */
@Mixin(IconSet.class)
abstract class IconSetMixin {
    @Inject(method = "getStandardIcons", at = @At("HEAD"), cancellable = true)
    private void veyra$icons(PackMetadataResources files, CallbackInfoReturnable<List<IoSupplier<InputStream>>> icons) {
        icons.setReturnValue(
                Stream.of(256, 128, 48, 32, 16).map(IconSetMixin::veyra$icon).toList());
    }

    @Unique
    private static IoSupplier<InputStream> veyra$icon(int side) {
        String file = "/assets/" + VeyraClient.ID + "/icons/" + side + ".png";
        return () -> {
            InputStream found = VeyraClient.class.getResourceAsStream(file);
            if (found == null) {
                throw new FileNotFoundException(file);
            }
            return found;
        };
    }
}
