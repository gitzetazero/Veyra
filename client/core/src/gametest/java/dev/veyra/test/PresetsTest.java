// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.modules.Preset;
import dev.veyra.core.modules.Presets;
import dev.veyra.core.screen.ModulesScreen;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundSource;

/** Chooses presets as a person would and goes back to what there was. */
public final class PresetsTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (PhotosTest.WANTED != null
                || WebTest.WANTED != null
                || LooksTest.ONLY != null && !List.of(LooksTest.ONLY.split(",")).contains("presets")) {
            return;
        }
        TestInput input = context.getInput();
        input.resizeWindow(1920, 1080);
        context.runOnClient(client -> {
            client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            client.getLanguageManager().setSelected("es_es");
            client.options.languageCode = "es_es";
            client.reloadResourcePacks();
        });
        context.waitFor(client -> client.gui.overlay() == null, 1200);
        context.runOnClient(client -> {
            check(Presets.all().size() == 12, "there are twelve presets");
            for (Preset preset : Presets.all()) {
                check(preset.modules().size() > 5, preset.id() + " changes some modules");
                check(has("veyra.preset." + preset.id()), preset.id() + " has a name");
                check(has("veyra.preset." + preset.id() + ".about"), preset.id() + " says what it is like");
                for (int i = 0; i < 3; i++) {
                    check(
                            getClass().getResource("/assets/veyra/photos/" + preset.id() + "/" + i + ".jpg") != null,
                            preset.id() + " has its picture " + i);
                }
            }
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            context.runOnClient(client -> {
                Modules.ALL.forEach(module -> Modules.turn(module, false));
                Modules.turn(module("fps"), true);
                Modules.turn(module("wings"), true);
            });
            input.pressKey(InputConstants.KEY_RSHIFT);
            context.waitForScreen(ModulesScreen.class);
            Clicks.on(context, "Configuraciones");
            input.setCursorPos(1300, 420);
            context.waitTicks(25);
            context.takeScreenshot("presets-0-list");
            input.scroll(-4);
            context.waitTicks(12);
            context.takeScreenshot("presets-1-down");
            input.scroll(9);
            context.waitTicks(12);
            Clicks.on(context, "Sakura");
            context.waitTicks(2);
            context.takeScreenshot("presets-2-opening");
            context.waitTicks(25);
            context.takeScreenshot("presets-3-near");
            Clicks.on(context, "Usar");
            context.waitTicks(20);
            context.takeScreenshot("presets-4-used");
            context.runOnClient(client -> {
                Preset sakura = named("sakura");
                check(Presets.uses(sakura), "Sakura is in use");
                check(!module("wings").on(), "what it does not have is off");
                check(module("fps").on(), "what is not a visual stays as it was");
            });
            Clicks.on(context, "Foto 3");
            context.waitTicks(20);
            context.takeScreenshot("presets-5-third");
            Clicks.on(context, "Volver");
            context.waitTicks(15);
            input.setCursorPos(1300, 420);
            input.scroll(-4);
            context.waitTicks(15);
            Clicks.on(context, "Neón 2099");
            context.waitTicks(15);
            Clicks.on(context, "Usar");
            context.waitTicks(15);
            context.takeScreenshot("presets-6-neon");
            context.runOnClient(client -> check(Presets.uses(named("neon")), "another one can be used after it"));
            Clicks.on(context, "Volver a lo mío");
            context.waitTicks(12);
            context.runOnClient(client -> {
                check(Presets.all().stream().noneMatch(Presets::uses), "no preset is in use");
                check(module("wings").on() && module("fps").on(), "what there was before is back");
                check(Modules.ALL.stream().filter(Module::on).count() == 2, "and nothing else");
            });
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(15);
            Clicks.on(context, "Buscar configuración");
            input.typeChars("penguin");
            context.waitTicks(10);
            context.takeScreenshot("presets-7-nothing");
            Clicks.on(context, "Todos");
            context.waitTicks(10);
            context.takeScreenshot("presets-8-all");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            check(context.computeOnClient(client -> client.gui.screen() == null), "the panel closes");
            context.runOnClient(client -> {
                for (Preset preset : Presets.all()) {
                    Presets.use(preset);
                    check(Presets.uses(preset), preset.id() + " is in use once it is chosen");
                }
            });
            context.waitTicks(10);
        }
    }

    private static boolean has(String text) {
        return !I18n.get(text).equals(text);
    }

    private static Module module(String id) {
        return Modules.ALL.stream()
                .filter(module -> module.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static Preset named(String id) {
        return Presets.all().stream()
                .filter(preset -> preset.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static void check(boolean right, String what) {
        if (!right) {
            throw new AssertionError("Not true: " + what);
        }
    }
}
