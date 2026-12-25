// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.HudModule;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.screen.ModulesScreen;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.sounds.SoundSource;

/** Plays with the modules as a person would and keeps pictures of it. */
public final class ModulesTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (LooksTest.ONLY != null) {
            return;
        }
        TestInput input = context.getInput();
        input.resizeWindow(1920, 1080);
        context.runOnClient(client -> {
            // Whoever runs this is using the computer for other things.
            client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            client.getLanguageManager().setSelected("es_es");
            client.options.languageCode = "es_es";
            client.reloadResourcePacks();
        });
        context.waitFor(client -> client.gui.overlay() == null, 1200);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("item replace entity @p armor.head with diamond_helmet[damage=44]");
            world.getServer().runCommand("item replace entity @p armor.chest with iron_chestplate");
            world.getServer().runCommand("item replace entity @p armor.feet with diamond_boots[damage=400]");
            world.getServer().runCommand("effect give @p speed 72 1");
            world.getServer().runCommand("effect give @p night_vision 270");
            context.waitTicks(20);
            check(on(context) == 0, "every module starts off");
            context.takeScreenshot("0-nothing");

            input.pressKey(InputConstants.KEY_RSHIFT);
            context.waitForScreen(ModulesScreen.class);
            context.waitTicks(10);
            context.takeScreenshot("1-all-off");
            for (String place : List.of("Visuales", "Información", "Todos")) {
                click(context, place);
                context.waitTicks(10);
                context.takeScreenshot("1-" + place);
            }
            for (Module module : List.of(Modules.SKY, Modules.KILLS)) {
                click(context, "Buscar un módulo");
                input.typeChars(module.name().getString());
                context.waitTicks(4);
                click(context, module.name().getString());
                context.waitTicks(8);
                context.takeScreenshot("details-" + module.id());
                click(context, module.name().getString());
                click(context, "Todos");
                context.waitTicks(6);
            }
            List<Module> all = Modules.ALL.stream().filter(Modules::here).toList();
            check(all.size() == Modules.ALL.size() - 4, "what is for Hypixel is only there");
            for (Module module : all) {
                turn(context, module);
            }
            String off = String.join(
                    ", ",
                    all.stream().filter(module -> !module.on()).map(Module::id).toList());
            check(off.isEmpty(), "a click turns each one on, but not " + off);
            // How to change each one, with its example, which is drawn too.
            for (Module module : all) {
                click(context, "Buscar un módulo");
                input.typeChars(module.name().getString());
                context.waitTicks(6);
                click(context, module.name().getString());
                context.waitTicks(3);
                click(context, "Todos");
            }
            click(context, all.getLast().name().getString());
            context.waitTicks(10);
            context.waitTicks(10);
            context.takeScreenshot("2-all-on");

            click(context, "Mover en pantalla");
            context.waitTicks(5);
            context.takeScreenshot("3-moving");
            HudModule coords = Modules.shown().get(1);
            int before = coords.x();
            point(input, coords.x() + 20, coords.y() + 20);
            input.holdMouse(1);
            context.waitTick();
            input.moveCursor(300, 200);
            context.waitTick();
            input.releaseMouse(1);
            context.waitTicks(2);
            check(coords.x() > before + 200, "dragging moves a module, from " + before + " to " + coords.x());
            context.takeScreenshot("4-moved");

            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(ModulesScreen.class);
            input.pressKey(InputConstants.KEY_RSHIFT);
            context.waitForScreen(null);
            input.holdKey(options -> options.keyUp);
            input.holdKey(options -> options.keyJump);
            for (int i = 0; i < 5; i++) {
                input.pressMouse(1);
                context.waitTick();
            }
            context.waitTicks(3);
            context.takeScreenshot("5-playing");
            input.releaseKey(options -> options.keyUp);
            input.releaseKey(options -> options.keyJump);
            input.holdKey(options -> VeyraClient.EMOTES);
            context.waitTicks(8);
            context.takeScreenshot("5-wheel");
            input.releaseKey(options -> VeyraClient.EMOTES);
            context.waitForScreen(null);
            float angle = context.computeOnClient(
                    client -> client.gameRenderer.mainCamera().getFov());
            input.holdKey(InputConstants.KEY_C);
            context.waitTicks(10);
            float closer = context.computeOnClient(
                    client -> client.gameRenderer.mainCamera().getFov());
            check(closer < angle / 3, "zoom looks closer, from " + angle + " to " + closer);
            context.takeScreenshot("6-zoom");
            input.releaseKey(InputConstants.KEY_C);

            input.pressKey(InputConstants.KEY_RSHIFT);
            context.waitForScreen(ModulesScreen.class);
            context.waitTicks(10);
            input.resizeWindow(854, 480);
            context.waitTicks(5);
            context.takeScreenshot("7-small");
            input.scroll(-3);
            context.waitTicks(2);
            context.takeScreenshot("8-small-end");
            click(context, "Apagar todos");
            check(on(context) == 0, "all of them can be turned off at once");
        }
    }

    private static long on(ClientGameTestContext context) {
        return context.computeOnClient(
                client -> Modules.ALL.stream().filter(Module::on).count());
    }

    /** Looks for it as a person would, since it may be out of sight. */
    private static void turn(ClientGameTestContext context, Module module) {
        click(context, "Buscar un módulo");
        context.getInput().typeChars(module.name().getString());
        context.waitTicks(5);
        click(context, "Activar " + module.name().getString());
        click(context, "Todos");
        context.waitTicks(2);
    }

    private static void click(ClientGameTestContext context, String name) {
        Clicks.on(context, name);
    }

    private static void point(TestInput input, int x, int y) {
        input.setCursorPos(x, y);
    }

    private static void check(boolean right, String what) {
        if (!right) {
            throw new AssertionError("Not true: " + what);
        }
    }
}
