// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.Util;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import org.jspecify.annotations.Nullable;

/** Whether the player is in Hypixel, and what that server shows of the game that is being played. It never writes. */
public final class Hypixel {
    private static boolean here;
    private static @Nullable ClientLevel level;
    private static long since;
    private static String game = "";

    private Hypixel() {}

    static void start() {
        ClientReceiveMessageEvents.ALLOW_GAME.register(
                (message, bar) -> bar || !here || Modules.hypixel(message.getString()));
    }

    public static boolean here() {
        return here;
    }

    /** Whether this address is one of theirs. */
    static boolean is(String address) {
        String host = address.toLowerCase(Locale.ROOT).trim();
        int port = host.indexOf(':');
        host = port < 0 ? host : host.substring(0, port);
        host = host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }

    /** Looks at where the player is. Returns whether they have just come in or left. */
    static boolean changed(Minecraft client) {
        ServerData server = client.getCurrentServer();
        boolean now = client.level != null && server != null && is(server.ip);
        boolean changed = now != here;
        here = now;
        if (now) {
            if (client.level != level) {
                level = client.level;
                since = Util.getMillis();
            }
            Objective board = level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
            game = board == null
                    ? ""
                    : board.getDisplayName().getString().replaceAll("§.", "").trim();
        } else {
            level = null;
        }
        return changed;
    }

    static String game() {
        return game;
    }

    static long seconds() {
        return since == 0 ? 0 : (Util.getMillis() - since) / 1000;
    }
}
