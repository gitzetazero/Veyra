// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.veyra.core.OldServers;
import io.netty.channel.ChannelFuture;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** What the game does, away from the screen, to go into a server. */
@Mixin(targets = "net.minecraft.client.gui.screens.ConnectScreen$1")
abstract class ServerConnectorMixin {
    @Shadow
    @Final
    ServerAddress val$hostAndPort;

    @Shadow
    @Final
    ServerData val$server;

    @WrapOperation(
            method = "run",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;get()Ljava/lang/Object;", remap = false))
    private Object veyra$meet(Optional<InetSocketAddress> address, Operation<Object> usual) {
        if (OldServers.here()) {
            OldServers.meet(val$hostAndPort, address.get(), val$server);
        }
        return usual.call(address);
    }

    @WrapOperation(
            method = "run",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/network/Connection;connect(Ljava/net/InetSocketAddress;Lnet/minecraft/server/network/EventLoopGroupHolder;Lnet/minecraft/network/Connection;)Lio/netty/channel/ChannelFuture;"))
    private ChannelFuture veyra$leave(
            InetSocketAddress address,
            EventLoopGroupHolder group,
            Connection connection,
            Operation<ChannelFuture> usual) {
        ChannelFuture future = usual.call(address, group, connection);
        if (OldServers.here()) {
            OldServers.leave(future.channel());
        }
        return future;
    }
}
