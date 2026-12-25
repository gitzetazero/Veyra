// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import dev.veyra.core.modules.Modules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only what draws a block asks for this. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {
    @Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
    private void veyra$straight(BlockPos pos, CallbackInfoReturnable<Long> info) {
        if (Modules.STRAIGHT.on()) {
            info.setReturnValue(0L);
        }
    }
}
