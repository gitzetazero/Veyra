// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.ProfileResult;
import com.mojang.authlib.services.signaling.MinecraftServicesSignalingService;
import com.mojang.realmsclient.gui.RealmsDataFetcher;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What belongs to the account that plays, which the game only expects to know once. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Mutable
    @Accessor("user")
    void veyra$user(User user);

    @Mutable
    @Accessor("userApiService")
    void veyra$api(UserApiService api);

    @Mutable
    @Accessor("userPropertiesFuture")
    void veyra$can(CompletableFuture<UserApiService.UserProperties> can);

    @Mutable
    @Accessor("profileFuture")
    void veyra$profile(CompletableFuture<@Nullable ProfileResult> profile);

    @Mutable
    @Accessor("playerSocialManager")
    void veyra$social(PlayerSocialManager social);

    @Accessor("remoteFriendListUpdateHandler")
    RemoteFriendListUpdateHandler veyra$friends();

    @Mutable
    @Accessor("remoteFriendListUpdateHandler")
    void veyra$friends(RemoteFriendListUpdateHandler friends);

    @Accessor("telemetryManager")
    ClientTelemetryManager veyra$telemetry();

    @Mutable
    @Accessor("telemetryManager")
    void veyra$telemetry(ClientTelemetryManager telemetry);

    @Mutable
    @Accessor("profileKeyPairManager")
    void veyra$keys(ProfileKeyPairManager keys);

    @Mutable
    @Accessor("reportingContext")
    void veyra$reports(ReportingContext reports);

    @Accessor("signalingClient")
    @Nullable
    MinecraftServicesSignalingService veyra$signals();

    @Mutable
    @Accessor("signalingClient")
    void veyra$signals(MinecraftServicesSignalingService signals);

    @Mutable
    @Accessor("realmsDataFetcher")
    void veyra$realms(RealmsDataFetcher realms);
}
