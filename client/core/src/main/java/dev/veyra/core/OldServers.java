// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core;

import com.viaversion.viafabricplus.ViaFabricPlus;
import com.viaversion.viafabricplus.api.protocoltranslator.ProtocolTranslation;
import com.viaversion.viafabricplus.api.settings.impl.GeneralSettings;
import com.viaversion.viafabricplus.api.settings.impl.Orientation;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.protocol.version.VersionType;
import dev.veyra.core.mixin.DisconnectedScreenAccessor;
import dev.veyra.core.screen.Again;
import io.netty.channel.Channel;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Servers of older versions. ViaFabricPlus speaks their language and brings back how the game was then, such as hitting
 * without waiting in 1.8. VEYRA finds out by itself which version each server is, so there is nothing to choose.
 *
 * <p>Only for when that mod is there: ask {@link #here} before anything else.
 */
public final class OldServers {
    /** 1.7.2, the first one that answers in this way. */
    private static final int FIRST = 4;

    private static final boolean HERE = FabricLoader.getInstance().isModLoaded("viafabricplus");

    /** Who came in a moment ago and has to wait before coming in again, in ticks: many servers ask for that. */
    private static final int WAIT = 80;

    /** Counts the servers, so that leaving one says nothing about the next. */
    private static int turn;

    /** A server that the player goes into, and the versions that it has already refused. */
    private record Visit(ServerAddress address, ServerData server, Set<Integer> refused) {}

    /** After this many versions, the server does not want this player. */
    private static final int CHANCES = 2;

    private static final String COMMAND = "veyra-version";

    private static volatile @Nullable Visit visit;
    private static volatile int spoken;
    private static volatile @Nullable Integer offered;
    /** What each server asked for, until the game closes. */
    private static final Map<String, Integer> LEARNED = new ConcurrentHashMap<>();

    private OldServers() {}

    public static boolean here() {
        return HERE;
    }

    static void start() {
        speak(own());
        GeneralSettings settings = ViaFabricPlus.api().settings().general();
        settings.multiplayerScreenButtonOrientation().setValue(Orientation.NONE);
        settings.addServerScreenButtonOrientation().setValue(Orientation.NONE);
        settings.directConnectScreenButtonOrientation().setValue(Orientation.NONE);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof DisconnectedScreen lost) {
                refused(client, lost);
            }
        });
        ClientReceiveMessageEvents.GAME.register((message, bar) -> {
            if (!bar) {
                offer(message);
            }
        });
        ClientCommandRegistrationCallback.EVENT.register((commands, access) ->
                commands.register(ClientCommands.literal(COMMAND).executes(command -> {
                    Integer version = offered;
                    Minecraft client = command.getSource().getClient();
                    // Not while the game is still reading the click.
                    client.schedule(() -> again(client, new TitleScreen(), version));
                    return 1;
                })));
    }

    /** Somebody is about to go into a server. This waits for its answer. */
    public static void meet(ServerAddress called, InetSocketAddress address, ServerData server) {
        synchronized (OldServers.class) {
            turn++;
        }
        Visit before = visit;
        String name = called.toString();
        if (before == null || !before.address().toString().equals(name) || before.server() != server) {
            // Somebody who has chosen a version wants that one.
            visit = ViaFabricPlus.api().protocolTranslation().serverVersion(server) != null
                    ? null
                    : new Visit(called, server, ConcurrentHashMap.newKeySet());
        }
        ProtocolVersion wanted = ViaFabricPlus.api().protocolTranslation().serverVersion(server);
        Integer learned = LEARNED.get(name);
        int found = wanted != null
                ? wanted.getOriginalVersion()
                : learned != null
                        ? learned
                        : ServerVersion.find(
                                known(),
                                own().getOriginalVersion(),
                                number -> ServerVersion.ask(address, called.getHost(), called.getPort(), number));
        ProtocolVersion version = ProtocolVersion.getProtocol(VersionType.RELEASE, found);
        VeyraClient.LOG.info("The server speaks {}", version.getName());
        spoken = found;
        offered = null;
        speak(version);
    }

    /** The names of every version that can be chosen for a server, the newest first. */
    public static List<String> names() {
        return versions().map(ProtocolVersion::getName).toList();
    }

    /** What the player has chosen for a server, or nothing if VEYRA finds it out. */
    public static @Nullable String chosen(ServerData server) {
        ProtocolVersion version = ViaFabricPlus.api().protocolTranslation().serverVersion(server);
        return version == null ? null : version.getName();
    }

    public static void choose(ServerData server, @Nullable String name) {
        ViaFabricPlus.api()
                .protocolTranslation()
                .setServerVersion(
                        server,
                        versions()
                                .filter(version -> version.getName().equals(name))
                                .findFirst()
                                .orElse(null));
    }

    private static Stream<ProtocolVersion> versions() {
        return ProtocolVersion.getReversedProtocols().stream()
                .filter(version -> version.getVersionType() == VersionType.RELEASE
                        && version.isKnown()
                        && version.getOriginalVersion() >= FIRST
                        && version.olderThanOrEqualTo(own()));
    }

    private static List<ServerVersion.Known> known() {
        return versions()
                .map(version -> new ServerVersion.Known(
                        version.getOriginalVersion(), List.copyOf(version.getIncludedVersions())))
                .toList();
    }

    /** Behind a proxy, only the server that says no knows which version it wants. It says so when it throws one out. */
    private static void refused(Minecraft client, DisconnectedScreen lost) {
        Visit now = visit;
        if (now == null) {
            return;
        }
        DisconnectedScreenAccessor screen = (DisconnectedScreenAccessor) lost;
        now.refused().add(spoken);
        ServerVersion.wanted(known(), screen.veyra$details().reason().getString(), now.refused())
                .ifPresentOrElse(
                        version -> {
                            if (now.refused().size() <= CHANCES) {
                                client.schedule(() -> again(client, screen.veyra$parent(), version));
                            }
                        },
                        () -> {
                            LEARNED.remove(now.address().toString());
                            visit = null;
                        });
    }

    /**
     * A place inside a server may ask for another version in the chat. Anybody could write that, so nothing happens until
     * the player presses it.
     */
    private static void offer(Component message) {
        Visit now = visit;
        if (now == null || Minecraft.getInstance().getCurrentServer() == null) {
            return;
        }
        ServerVersion.wanted(known(), message.getString(), Set.of(spoken)).ifPresent(version -> {
            if (offered != null && offered == version) {
                return;
            }
            offered = version;
            Minecraft client = Minecraft.getInstance();
            client.schedule(() -> client.gui
                    .hud
                    .getChat()
                    .addClientSystemMessage(Component.translatable("veyra.version.offer", name(version))
                            .withStyle(style -> style.withColor(0x5CF2C0)
                                    .withUnderlined(true)
                                    .withClickEvent(new ClickEvent.RunCommand("/" + COMMAND)))));
        });
    }

    private static void again(Minecraft client, Screen parent, @Nullable Integer version) {
        Visit now = visit;
        if (now == null || version == null) {
            return;
        }
        LEARNED.put(now.address().toString(), version);
        if (client.level != null) {
            client.disconnectFromWorld(Component.empty());
        }
        client.gui.setScreen(new Again(
                Component.translatable("veyra.version.again", name(version)),
                WAIT,
                parent,
                () -> ConnectScreen.startConnecting(parent, client, now.address(), now.server(), false, null)));
    }

    private static String name(int version) {
        return ProtocolVersion.getProtocol(VersionType.RELEASE, version).getName();
    }

    /** Everything goes back to this version when the player leaves, unless they are already going into another one. */
    public static void leave(Channel channel) {
        int now;
        synchronized (OldServers.class) {
            now = turn;
        }
        channel.closeFuture().addListener(closed -> {
            synchronized (OldServers.class) {
                if (now == turn) {
                    speak(own());
                }
            }
        });
    }

    private static ProtocolVersion own() {
        return ProtocolVersion.getProtocol(VersionType.RELEASE, SharedConstants.getProtocolVersion());
    }

    private static void speak(ProtocolVersion version) {
        ProtocolTranslation versions = ViaFabricPlus.api().protocolTranslation();
        versions.setTargetVersion(version);
    }
}
