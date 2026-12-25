// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.link;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.FriendsService;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import com.mojang.authlib.services.ProfileResult;
import com.mojang.authlib.services.signaling.MinecraftServicesSignalingService;
import com.mojang.util.UndashedUuid;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.menu.Stage;
import dev.veyra.core.mixin.MinecraftAccessor;
import dev.veyra.core.mixin.RealmsClientAccessor;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** The accounts of the launcher. The one that is in use there is the one that plays here. */
public final class Crew {
    /** `face` is the picture of its skin, if it has one of its own. */
    public record Account(
            String id,
            String name,
            boolean premium,
            @Nullable Identifier face) {
        /** The one that the game knows it by. */
        public UUID uuid() {
            return premium ? UndashedUuid.fromStringLenient(id) : UUID.nameUUIDFromBytes(offline(name));
        }

        private static byte[] offline(String name) {
            return ("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static List<Account> all = List.of();
    private static String active = "";
    private static String code = "";
    private static String problem = "";
    /** What to do once nobody is playing, because the account cannot change in the middle of a game. */
    private static @Nullable Runnable later;

    /** Counts who has come in, so that somebody who is slow does not take the place of the next one. */
    private static int turn;

    private Crew() {}

    public static List<Account> all() {
        return all;
    }

    public static String active() {
        return active;
    }

    /** The code to type on Microsoft's page, or nothing. */
    public static String code() {
        return code;
    }

    /** Why nobody could sign in the last time, or nothing. */
    public static String problem() {
        return problem;
    }

    static void follow(JsonObject said) {
        JsonObject accounts = said.getAsJsonObject("accounts");
        all = StreamSupport.stream(accounts.getAsJsonArray("list").spliterator(), false)
                .map(JsonElement::getAsJsonObject)
                .map(one -> {
                    String id = Link.text(one, "id");
                    Identifier face = Images.put("face/" + Images.name(id), Link.text(one, "face"));
                    return new Account(
                            id, Link.text(one, "name"), Link.text(one, "kind").equals("premium"), face);
                })
                .toList();
        active = Link.text(accounts, "active");
        code = Link.text(said, "code");
        problem = Link.text(said, "problem");
    }

    /** Asks the launcher for another account. `then` gets why it could not be, or nothing. */
    public static void choose(Account account, Consumer<String> then) {
        JsonObject ask = Link.of("selectAccount");
        ask.addProperty("id", account.id);
        Link.ask(ask, answer -> then.accept(Link.text(answer, "problem")));
    }

    /** Opens Microsoft's page to add one. */
    public static void add(Consumer<String> then) {
        Link.ask(Link.of("addAccount"), answer -> then.accept(Link.text(answer, "problem")));
    }

    public static void cancel() {
        Link.say(Link.of("cancelAccount"));
    }

    public static void tick(Minecraft client) {
        if (later != null && client.level == null && client.getConnection() == null) {
            Runnable now = later;
            later = null;
            now.run();
        }
    }

    static void enter(String id, String name, String token) {
        int mine = ++turn;
        UUID uuid = UndashedUuid.fromStringLenient(id);
        Minecraft client = Minecraft.getInstance();
        CompletableFuture.supplyAsync(() -> Entry.of(client, uuid, name, token), Util.nonCriticalIoPool())
                .whenCompleteAsync(
                        (entry, err) -> {
                            if (err != null) {
                                VeyraClient.LOG.error("The account could not be changed", err);
                            } else if (mine == turn) {
                                later = () -> entry.use(client);
                                tick(client);
                            }
                        },
                        client);
    }

    /** Everything that the game keeps about who plays. It is made apart, because it asks Mojang. */
    private record Entry(
            User user,
            UserApiService api,
            UserApiService.UserProperties can,
            @Nullable ProfileResult profile,
            FriendsService friends,
            MinecraftServicesSignalingService signals) {
        static Entry of(Minecraft client, UUID uuid, String name, String token) {
            boolean offline = token.isEmpty();
            User user = new User(name, uuid, offline ? "0" : token, Optional.empty(), Optional.empty());
            MinecraftServicesDiscoveryService services = MinecraftServicesDiscoveryService.create(
                    client.getProxy(), true, SharedConstants.getCurrentVersion().id());
            UserApiService api = offline ? UserApiService.OFFLINE : services.createUserApiService(token);
            UserApiService.UserProperties can = UserApiService.OFFLINE_PROPERTIES;
            try {
                can = api.fetchProperties();
            } catch (AuthenticationException err) {
                VeyraClient.LOG.warn("Mojang did not say what the account can do", err);
            }
            ProfileResult profile =
                    offline ? null : client.services().sessionService().fetchProfile(uuid, true);
            if (profile != null) {
                // Its skin is ready before it comes in.
                client.getSkinManager().get(profile.profile()).join();
            }
            return new Entry(
                    user,
                    api,
                    can,
                    profile,
                    services.createFriendsService(user.getAccessToken()),
                    services.createSignalingService(user.getAccessToken()));
        }

        void use(Minecraft client) {
            MinecraftAccessor game = (MinecraftAccessor) client;
            boolean other = !client.getUser().getProfileId().equals(user.getProfileId());
            client.getPlayerSocialManager().stopOnlineMode();
            game.veyra$friends().close();
            if (game.veyra$signals() != null) {
                game.veyra$signals().close();
            }
            game.veyra$telemetry().close();

            game.veyra$user(user);
            game.veyra$api(api);
            game.veyra$can(CompletableFuture.completedFuture(can));
            game.veyra$profile(CompletableFuture.completedFuture(profile));
            RemoteFriendListUpdateHandler updates = new RemoteFriendListUpdateHandler(friends, client);
            game.veyra$friends(updates);
            PlayerSocialManager social = new PlayerSocialManager(client, api, friends, updates);
            game.veyra$social(social);
            if (social.isFriendListEnabled()) {
                updates.start();
            }
            game.veyra$telemetry(new ClientTelemetryManager(client, api, user));
            game.veyra$keys(ProfileKeyPairManager.create(api, user, client.gameDirectory.toPath()));
            game.veyra$reports(ReportingContext.create(ReportEnvironment.local(), api));
            game.veyra$signals(signals);
            signals.addPresenceListener(social.getPresenceHandler()::updatePresenceWith);
            signals.addFriendsListener(update -> updates.applyFriendUpdate(update.updateType(), update.friendDto()));
            signals.start();
            RealmsClientAccessor.veyra$forget(null);
            game.veyra$realms(new com.mojang.realmsclient.gui.RealmsDataFetcher(
                    com.mojang.realmsclient.client.RealmsClient.getOrCreate(client)));
            VeyraClient.LOG.info("Now it is {} who plays", user.getName());
            if (other) {
                Worn.forget();
                Stage.change();
            }
        }
    }

    /** Who plays now, as others will see them. */
    public static GameProfile now() {
        return Minecraft.getInstance().getGameProfile();
    }
}
