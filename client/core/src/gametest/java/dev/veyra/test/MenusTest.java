// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.screen.ModulesScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/** Goes through the game's own menus as a person would and keeps pictures of them. */
public final class MenusTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (LooksTest.ONLY != null) {
            return;
        }
        TestInput input = context.getInput();
        input.resizeWindow(1920, 1080);
        context.runOnClient(client -> {
            client.options.skipMultiplayerWarning = true;
            client.options.guiScale().set(3);
            client.resizeGui();
        });
        Player player = new Player(context);
        player.sees(TitleScreen.class, "title");
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            input.pressKey(InputConstants.KEY_ESCAPE);
            player.sees(PauseScreen.class, "pause");
            player.click("veyra.modules");
            player.sees(ModulesScreen.class, null);
            input.pressKey(InputConstants.KEY_ESCAPE);
            player.sees(PauseScreen.class, null);
            player.click("gui.stats");
            player.sees(StatsScreen.class, "stats");
            input.pressKey(InputConstants.KEY_ESCAPE);
            player.click("menu.options");
            player.sees(OptionsScreen.class, "options-playing");
            input.pressKey(InputConstants.KEY_ESCAPE);
            player.sees(PauseScreen.class, null);
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
        }
        context.waitForScreen(TitleScreen.class);
        player.click("menu.singleplayer");
        player.sees(SelectWorldScreen.class, "worlds");
        context.runOnClient(client -> client.gui.setScreen(new ConfirmScreen(
                yes -> {},
                Component.translatable("selectWorld.deleteQuestion"),
                Component.translatable("selectWorld.deleteWarning", "La isla"))));
        player.sees(ConfirmScreen.class, "question");
        context.runOnClient(client -> client.gui.setScreen(new SelectWorldScreen(new TitleScreen())));
        player.sees(SelectWorldScreen.class, null);
        player.click("selectWorld.create");
        player.sees(CreateWorldScreen.class, "create");
        player.click("createWorld.tab.world.title");
        context.waitTicks(3);
        context.takeScreenshot("menu-create-world");
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.sees(SelectWorldScreen.class, null);
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.click("menu.multiplayer");
        player.sees(JoinMultiplayerScreen.class, "servers");
        player.click("selectServer.add");
        player.sees(ManageServerScreen.class, "add-server");
        input.pressKey(InputConstants.KEY_ESCAPE);
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.click("menu.options");
        player.sees(OptionsScreen.class, "options");
        player.click("options.sounds");
        player.sees(SoundOptionsScreen.class, "sounds");
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.click("options.controls");
        player.sees(ControlsScreen.class, "controls");
        player.click("controls.keybinds");
        player.sees(KeyBindsScreen.class, "keys");
        input.pressKey(InputConstants.KEY_ESCAPE);
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.click("options.language");
        player.sees(LanguageSelectScreen.class, "language");
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.click("options.resourcepack");
        player.sees(PackSelectionScreen.class, "packs");
        input.resizeWindow(854, 480);
        player.sees(PackSelectionScreen.class, "small-packs");
        input.pressKey(InputConstants.KEY_ESCAPE);
        // The first time, the game notes which packs it has and loads them again.
        context.waitFor(client -> client.gui.overlay() == null);
        player.sees(OptionsScreen.class, "small-options");
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.sees(TitleScreen.class, "small-title");
        player.click("menu.singleplayer");
        player.sees(SelectWorldScreen.class, "small-worlds");
        input.pressKey(InputConstants.KEY_ESCAPE);
        player.click("menu.multiplayer");
        player.click("selectServer.add");
        player.sees(ManageServerScreen.class, "small-add-server");
        input.pressKey(InputConstants.KEY_ESCAPE);
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.runOnClient(client -> client.gui.setScreen(new DisconnectedScreen(
                new TitleScreen(),
                Component.translatable("disconnect.lost"),
                Component.translatable("disconnect.timeout"))));
        player.sees(DisconnectedScreen.class, "small-lost");
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
        player.sees(TitleScreen.class, null);
        input.resizeWindow(1920, 1080);
        context.waitTicks(3);
    }

    /** Whoever is in front of the screen. */
    private record Player(ClientGameTestContext context) {
        /** Presses what has these words, by the name that the game gives them in every language. */
        void click(String name) {
            Clicks.on(context, context.computeOnClient(client -> I18n.get(name)));
        }

        /** Waits for a screen, checks that nothing is out of its window and keeps a picture of it if it has a name. */
        void sees(Class<? extends Screen> screen, String picture) {
            context.waitForScreen(screen);
            context.waitTicks(4);
            String outside = context.computeOnClient(client -> Clicks.outside(client.gui.screen()));
            Clicks.check(outside.isEmpty(), "everything is inside the window, but not " + outside);
            if (picture != null) {
                context.takeScreenshot("menu-" + picture);
            }
        }
    }
}
