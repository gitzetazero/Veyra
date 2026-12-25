// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.veyra.core.modules.Modules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
abstract class ClientClockInstanceMixin {
    @ModifyReturnValue(method = "totalTicks", at = @At("RETURN"))
    private long veyra$hour(long ticks) {
        return Modules.DAYTIME.on() ? Modules.DAYTIME.ticks(ticks) : ticks;
    }

    @ModifyReturnValue(method = "partialTick", at = @At("RETURN"))
    private float veyra$still(float part) {
        return Modules.DAYTIME.on() ? 0 : part;
    }
}
