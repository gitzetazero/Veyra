// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.OldServers;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Hypixel;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.screen.Again;
import dev.veyra.core.screen.ModulesScreen;
import dev.veyra.core.screen.Versions;
import java.io.IOException;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.ClientBrandRetriever;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/** Goes into a 1.8 server without choosing any version and fights as people did then. */
public final class OldServersTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (LooksTest.ONLY != null && !LooksTest.ONLY.contains("servers")) {
            return;
        }
        TestInput input = context.getInput();
        context.waitForScreen(TitleScreen.class);
        try (OldServer server = new OldServer(false)) {
            enter(context, server);
            context.waitFor(client -> client.player != null
                    && client.gui.screen() == null
                    && client.level.getEntity(OldServer.ZOMBIE) != null
                    && !client.player.getMainHandItem().isEmpty());
            Clicks.check(server.spoken == 47, "it speaks 1.8 to the server, not " + server.spoken);
            context.waitTicks(20);
            int clicks = 6;
            for (int i = 0; i < clicks; i++) {
                input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTick();
                float strength = context.computeOnClient(client -> client.player.getAttackStrengthScale(1));
                Clicks.check(strength >= 1, "there is no waiting between hits: " + strength);
            }
            context.waitTicks(4);
            Clicks.check(server.hits.get() == clicks, "every hit arrives: " + server.hits.get());
            input.holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(4);
            Clicks.check(
                    context.computeOnClient(client -> client.player.isUsingItem()),
                    "the sword blocks with the right button");
            context.takeScreenshot("old-server");
            input.releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            Clicks.check(server.blocks.get() > 0, "the server knows that the sword blocks");
            Clicks.check(server.wrong == null, "the server understood everything: " + server.wrong);
            context.runOnClient(client -> client.disconnectFromWorld(Component.empty()));
            context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
            context.waitForScreen(TitleScreen.class);
        } catch (IOException bad) {
            throw new AssertionError(bad);
        }
        behindProxy(context);
        chosen(context);
    }

    /** A server of the list with a version of its own, called as Hypixel is to see what is only there. */
    private static void chosen(ClientGameTestContext context) {
        String brand = context.computeOnClient(client -> ClientBrandRetriever.getClientModName());
        Clicks.check(brand.equals("github.com/gitzetazero/Veyra"), "servers know that this is VEYRA, not " + brand);
        ServerData data = new ServerData("Hypixel 1.8", "mc.hypixel.net", ServerData.Type.OTHER);
        context.runOnClient(client -> client.gui.setScreen(new ManageServerScreen(
                new TitleScreen(), Component.translatable("manageServer.edit.title"), done -> {}, data)));
        context.waitTicks(20);
        context.takeScreenshot("version-server");
        context.runOnClient(client -> client.gui.setScreen(new Versions(client.gui.screen(), data)));
        context.waitTicks(20);
        context.takeScreenshot("version-list");
        context.runOnClient(client -> {
            OldServers.choose(data, "1.8.x");
            client.gui.screen().onClose();
        });
        context.waitTicks(20);
        context.takeScreenshot("version-chosen");
        try (OldServer server = new OldServer(true)) {
            context.runOnClient(client -> ConnectScreen.startConnecting(
                    new TitleScreen(), client, ServerAddress.parseString(server.address()), data, false, null));
            context.waitFor(client -> client.player != null && client.gui.screen() == null, 600);
            Clicks.check(server.refusals.get() == 0, "it goes in at once with the version that was chosen");
            context.waitTicks(5);
            Clicks.check(context.computeOnClient(client -> Hypixel.here()), "it knows that it is in Hypixel");
            context.runOnClient(client -> Modules.ALL.stream()
                    .filter(module -> module.category() == Category.HYPIXEL || module.category() == Category.COMBAT)
                    .forEach(module -> Modules.turn(module, true)));
            context.getInput().pressMouse(1);
            context.waitTicks(10);
            context.takeScreenshot("hypixel");
            context.getInput().pressKey(InputConstants.KEY_RSHIFT);
            context.waitForScreen(ModulesScreen.class);
            Clicks.on(context, "Hypixel");
            context.waitTicks(20);
            context.takeScreenshot("hypixel-panel");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.runOnClient(client -> {
                Modules.ALL.forEach(module -> Modules.turn(module, false));
                client.disconnectFromWorld(Component.empty());
                client.gui.setScreen(new TitleScreen());
            });
            context.waitTicks(5);
            Clicks.check(!context.computeOnClient(client -> Hypixel.here()), "and that it has left");
        } catch (IOException bad) {
            throw new AssertionError(bad);
        }
    }

    /** The proxy takes any version, but what is behind it does not, and only says so at the door. */
    private static void behindProxy(ClientGameTestContext context) {
        try (OldServer server = new OldServer(true)) {
            enter(context, server);
            context.waitFor(client -> client.gui.screen() instanceof Again);
            context.waitTicks(10);
            context.takeScreenshot("version-again");
            context.waitFor(client -> client.player != null && client.gui.screen() == null, 600);
            Clicks.check(server.refusals.get() == 1, "one try is enough: " + server.refusals.get());
            Clicks.check(server.spoken == 47, "it comes in with what the server asked for, not " + server.spoken);
            context.waitTicks(20);
            context.takeScreenshot("version-offer");
            context.runOnClient(client -> client.player.connection.sendCommand("veyra-version"));
            context.waitFor(client -> server.spoken == 340, 600);
            // It was not true, so it goes back to the one that worked.
            context.waitFor(client -> server.spoken == 47 && client.player != null && client.gui.screen() == null, 600);
            context.runOnClient(client -> client.disconnectFromWorld(net.minecraft.network.chat.Component.empty()));
            context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
            context.waitForScreen(TitleScreen.class);
        } catch (IOException bad) {
            throw new AssertionError(bad);
        }
    }

    private static void enter(ClientGameTestContext context, OldServer server) {
        context.runOnClient(client -> {
            String address = server.address();
            ConnectScreen.startConnecting(
                    new TitleScreen(),
                    client,
                    ServerAddress.parseString(address),
                    new ServerData("1.8", address, ServerData.Type.OTHER),
                    false,
                    null);
        });
    }
}
