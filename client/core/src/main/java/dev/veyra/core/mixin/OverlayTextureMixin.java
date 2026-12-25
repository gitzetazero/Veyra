// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OverlayTexture.class)
abstract class OverlayTextureMixin {
    @ModifyReturnValue(method = "getTextureView", at = @At("RETURN"))
    private GpuTextureView veyra$hurt(GpuTextureView usual) {
        return Modules.HURT.view(usual);
    }
}
