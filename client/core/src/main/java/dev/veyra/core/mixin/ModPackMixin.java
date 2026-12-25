// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.veyra.core.VeyraClient;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.impl.resource.pack.ModNioPackResources;
import net.minecraft.server.packs.PackType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * VEYRA is inside the game's own file, so Fabric takes everything of the game for VEYRA's too and would load it twice.
 * If this stops working the game still runs, only slower to start.
 */
@Mixin(value = ModNioPackResources.class, remap = false)
abstract class ModPackMixin {
    @ModifyReturnValue(method = "readNamespaces", at = @At("RETURN"), require = 0)
    private static Map<PackType, Set<String>> veyra$onlyItsOwn(
            Map<PackType, Set<String>> found, java.util.List<java.nio.file.Path> paths, String mod) {
        if (!mod.equals(VeyraClient.ID)) {
            return found;
        }
        return found.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().contains(VeyraClient.ID) ? Set.of(VeyraClient.ID) : Set.of()));
    }
}
