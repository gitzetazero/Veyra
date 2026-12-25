// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    /** Only the usual fog: under water, in lava or without sight, what the game shows matters. */
    @ModifyReturnValue(method = "setupFog", at = @At("RETURN"))
    private FogData veyra$horizon(
            FogData fog, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true) ClientLevel level) {
        if (camera.getFogType() != FogType.NONE
                || camera.entity() instanceof LivingEntity living
                        && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) {
            return fog;
        }
        if (Modules.SKY.on() && level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD) {
            Modules.SKY.fog(fog.color);
        }
        if (Modules.MIST.on()) {
            Modules.MIST.fog(fog);
        }
        return fog;
    }
}
