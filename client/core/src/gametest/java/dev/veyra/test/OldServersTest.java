// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Goes into a 1.8 server without choosing any version and fights as people did then. */
public final class OldServersTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (LooksTest.ONLY != null) {
            return;
        }
        TestInput input = context.getInput();
        context.waitForScreen(TitleScreen.class);
        try (OldServer server = new OldServer()) {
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
            context.runOnClient(client -> client.disconnectFromWorld(net.minecraft.network.chat.Component.empty()));
            context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
            context.waitForScreen(TitleScreen.class);
        } catch (IOException bad) {
            throw new AssertionError(bad);
        }
    }
}
