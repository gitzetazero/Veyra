// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.mojang.realmsclient.client.RealmsClient;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Realms remembers who was playing when it was first asked. */
@Mixin(RealmsClient.class)
public interface RealmsClientAccessor {
    @Accessor("realmsClientInstance")
    static void veyra$forget(@Nullable RealmsClient next) {
        throw new AssertionError();
    }
}
