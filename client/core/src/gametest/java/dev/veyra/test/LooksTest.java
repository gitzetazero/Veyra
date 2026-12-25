// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Option;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.sounds.SoundSource;

/** Turns on each of the visual modules in a small place made for it and keeps pictures of all their styles. */
public final class LooksTest implements FabricClientGameTest {
    /** A pond, a tree, a wall and some snow-free ground around the player. */
    private static final List<String> PLACE = List.of(
            "time set 3000",
            "gamerule advance_time false",
            "fill ~-24 ~-1 ~-24 ~24 ~-1 ~24 grass_block",
            "fill ~-9 ~-2 ~8 ~3 ~-1 ~20 water",
            "fill ~6 ~ ~10 ~6 ~4 ~10 oak_log",
            "fill ~4 ~5 ~8 ~8 ~6 ~12 oak_leaves[persistent=true]",
            "fill ~5 ~7 ~9 ~7 ~8 ~11 oak_leaves[persistent=true]",
            "fill ~-12 ~ ~22 ~-4 ~5 ~22 stone_bricks",
            "fill ~10 ~ ~16 ~14 ~3 ~20 white_concrete",
            "setblock ~2 ~ ~6 lantern",
            "setblock ~-3 ~ ~5 poppy",
            "summon pig ~3 ~ ~7 {NoAI:1b,Rotation:[150f,0f]}",
            "tp @s ~ ~ ~ 0 8",
            "item replace entity @s weapon.mainhand with diamond_sword");

    @Override
    public void runTest(ClientGameTestContext context) {
        context.getInput().resizeWindow(1920, 1080);
        context.runOnClient(client ->
                client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0));
        String only = java.util.Objects.requireNonNullElse(System.getenv("VEYRA_LOOKS"), "");
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String step : PLACE) {
                world.getServer().runCommand("execute as @p at @s run " + step);
            }
            context.waitTicks(40);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("look-nothing");
            for (Module module : Modules.ALL) {
                if (!module.category().visual()
                        || !only.isEmpty() && !List.of(only.split(",")).contains(module.id())) {
                    continue;
                }
                world.getServer().runCommand("time set " + (module.id().equals("weather") ? 15000 : 3000));
                boolean behind = module.category() == Category.BODY;
                context.runOnClient(client -> {
                    client.options.setCameraType(behind ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
                    Modules.turn(module, true);
                });
                Choice choice = null;
                for (Option option : module.options()) {
                    if (option instanceof Choice found) {
                        choice = found;
                    }
                }
                int styles = choice == null ? 1 : choice.size();
                for (int i = 0; i < styles; i++) {
                    if (choice != null) {
                        Choice changed = choice;
                        int which = i;
                        context.runOnClient(client -> changed.choose(which));
                    }
                    context.waitTicks(i == 0 ? 14 : 8);
                    if (module.category() == Category.HANDS) {
                        context.takeScreenshot("look-" + module.id() + "-" + i + "-still");
                        context.getInput().pressMouse(1);
                        context.waitTicks(1);
                        context.takeScreenshot("look-" + module.id() + "-" + i + "-hit");
                        context.waitTicks(1);
                    }
                    context.takeScreenshot("look-" + module.id() + (styles > 1 ? "-" + i : ""));
                }
                context.runOnClient(client -> {
                    if (Modules.ALL.contains(module)) {
                        Modules.turn(module, false);
                    }
                });
            }
        }
    }
}
