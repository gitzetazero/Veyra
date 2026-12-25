// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    /** A totem has saved somebody. */
    @WrapOperation(
            method = "handleEntityEvent",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/particle/ParticleEngine;createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;I)V"))
    private void veyra$totem(
            ParticleEngine engine, Entity entity, ParticleOptions kind, int life, Operation<Void> usual) {
        boolean totem = kind == ParticleTypes.TOTEM_OF_UNDYING;
        if (totem && Modules.TOTEM.on()) {
            Modules.TOTEM.pop(entity);
        }
        if (!totem || !Modules.TOTEM.instead()) {
            usual.call(engine, entity, kind, life);
        }
    }

    @WrapOperation(
            method = "handleEntityEvent",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;displayItemActivation(Lnet/minecraft/world/item/ItemStack;)V"))
    private void veyra$bareTotem(LocalPlayer player, ItemStack item, Operation<Void> usual) {
        if (!Modules.TOTEM.bare()) {
            usual.call(player, item);
        }
    }
}
