// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Option;
import dev.veyra.core.option.Picture;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.sounds.SoundSource;

/** Turns on each of the visual modules in a small place made for it and keeps pictures of all their styles. */
public final class LooksTest implements FabricClientGameTest {
    /** Modules with commas between them, to see only those and leave out the other tests. */
    static final String ONLY = System.getenv("VEYRA_LOOKS");

    /** Not visuals, but with something to see in the world. */
    private static final Set<String> OTHERS =
            Set.of("waypoints", "alert", "fuse", "chat", "windows", "pulse", "clean", "quiet");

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
        if (PhotosTest.WANTED != null) {
            return;
        }
        context.getInput().resizeWindow(1920, 1080);
        context.runOnClient(client ->
                client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String step : PLACE) {
                run(world, step);
            }
            context.waitTicks(40);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("look-nothing");
            if (ONLY != null && ONLY.contains("panel")) {
                context.getInput().pressKey(InputConstants.KEY_RSHIFT);
                context.getInput().setCursorPos(1000, 640);
                for (int i = 0; i < 9; i++) {
                    context.waitTicks(16);
                    context.takeScreenshot("panel-" + i);
                    context.getInput().scroll(-5);
                }
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            }
            for (Module module : Modules.ALL) {
                if (!module.category().visual() && !OTHERS.contains(module.id())
                        || ONLY != null && !List.of(ONLY.split(",")).contains(module.id())) {
                    continue;
                }
                world.getServer().runCommand("time set " + (module.id().equals("weather") ? 15000 : 3000));
                boolean behind = module.category() == Category.BODY;
                context.runOnClient(client -> {
                    client.options.setCameraType(behind ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
                    Modules.turn(module, true);
                });
                prepare(context, world, module);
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
                    if (module == Modules.TOTEM) {
                        run(world, "item replace entity @s weapon.offhand with totem_of_undying");
                        run(world, "damage @s 100");
                        context.waitTicks(4);
                    } else if (module == Modules.TARGET) {
                        context.getInput().pressMouse(1);
                    } else if (module.id().equals("flights")) {
                        run(world, "summon arrow ~-7 ~1.5 ~9 {Motion:[1.1d,0.45d,0.0d]}");
                        run(world, "summon ender_pearl ~8 ~1 ~12 {Motion:[-0.8d,0.6d,0.0d]}");
                    } else if (module.id().equals("arrival")) {
                        run(world, "tp @s ~ ~ ~" + (i % 2 == 0 ? -14 : 14));
                    } else if (module.id().equals("shards")) {
                        run(world, "item replace entity @s weapon.mainhand with diamond_pickaxe");
                        run(world, "setblock ~ ~1 ~3 slime_block");
                        context.waitTicks(5);
                        context.getInput().pressMouse(1);
                        context.waitTicks(1);
                        context.takeScreenshot("look-shards-now");
                    } else if (module == Modules.WINDOWS) {
                        context.getInput().pressKey(InputConstants.KEY_E);
                        context.waitTicks(1);
                        context.takeScreenshot("look-windows-" + i + "-start");
                    }
                    context.waitTicks(module == Modules.TOTEM ? 6 : i == 0 ? 14 : 8);
                    if (module.category() == Category.HANDS) {
                        context.takeScreenshot("look-" + module.id() + "-" + i + "-still");
                        context.getInput().pressMouse(1);
                        context.waitTicks(1);
                        context.takeScreenshot("look-" + module.id() + "-" + i + "-hit");
                        context.waitTicks(1);
                    }
                    context.takeScreenshot("look-" + module.id() + (styles > 1 ? "-" + i : ""));
                }
                context.getInput().releaseKey(InputConstants.KEY_A);
                after(context, world, module);
                context.runOnClient(client -> {
                    if (Modules.ALL.contains(module)) {
                        Modules.turn(module, false);
                    }
                });
            }
        }
        if (ONLY == null || ONLY.contains("backdrop")) {
            context.runOnClient(client -> Modules.turn(Modules.BACKDROP, true));
            context.waitTicks(20);
            context.takeScreenshot("look-backdrop-menu");
            context.runOnClient(client -> Modules.turn(Modules.BACKDROP, false));
        }
    }

    private static void run(TestSingleplayerContext world, String command) {
        world.getServer().runCommand("execute as @p at @s run " + command);
    }

    private static void after(ClientGameTestContext context, TestSingleplayerContext world, Module module) {
        switch (module.id()) {
            case "crystals" -> run(world, "kill @e[type=end_crystal]");
            case "loot" -> run(world, "kill @e[type=item]");
            case "alert" -> {
                run(world, "gamemode creative");
                run(world, "effect give @s instant_health 1 10");
            }
            case "windows", "pulse" -> context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            case "waypoints" -> run(world, "tp @s ~ ~ ~16");
            case "arrival" -> run(world, "tp @s ~ ~ ~14");
            case "shards" -> run(world, "item replace entity @s weapon.mainhand with diamond_sword");
            case "frames" -> {
                run(world, "kill @e[type=item_frame]");
                run(world, "item replace entity @s weapon.mainhand with diamond_sword");
            }
            default -> {}
        }
        context.waitTicks(2);
    }

    private static void picture(ClientGameTestContext context, Module module) {
        Path file = context.takeScreenshot("look-own-picture");
        context.runOnClient(client -> module.options().stream()
                .filter(Picture.class::isInstance)
                .forEach(option -> ((Picture) option).take(file)));
    }

    /** What some modules need to have something to show. */
    private static void prepare(ClientGameTestContext context, TestSingleplayerContext world, Module module) {
        switch (module.id()) {
            case "crystals" -> {
                run(world, "summon end_crystal ~-1.3 ~ ~4.5 {ShowBottom:0b}");
                run(world, "summon end_crystal ~2.6 ~ ~8 {ShowBottom:0b}");
            }
            case "fuse" -> run(world, "summon tnt ~ ~ ~4 {fuse:55s,explosion_power:0f}");
            case "loot" -> {
                run(world, "summon item ~-1.6 ~1 ~3 {Item:{id:\"golden_apple\",count:1},PickupDelay:32767}");
                run(world, "summon item ~-0.6 ~1 ~3 {Item:{id:\"diamond_sword\",count:1},PickupDelay:32767}");
                run(world, "summon item ~0.4 ~1 ~3 {Item:{id:\"nether_star\",count:1},PickupDelay:32767}");
                run(world, "summon item ~1.3 ~1 ~3 {Item:{id:\"dragon_egg\",count:1},PickupDelay:32767}");
                run(world, "summon item ~2 ~1 ~3.5 {Item:{id:\"cobblestone\",count:64},PickupDelay:32767}");
                run(world, "summon item ~-3 ~1 ~8.8 {Item:{id:\"oak_log\",count:1},PickupDelay:32767}");
                run(world, "summon item ~-2 ~1 ~8.8 {Item:{id:\"trident\",count:1},PickupDelay:32767}");
                context.waitTicks(25);
            }
            case "alert" -> {
                run(world, "gamemode survival");
                context.waitTicks(3);
                run(world, "damage @s 16");
                context.waitTicks(25);
            }
            case "chat" -> {
                for (String said : List.of("gg", "gg", "gg", "¿otra?", "voy")) {
                    run(world, "say " + said);
                }
            }
            case "waypoints" -> {
                context.getInput().pressKey(InputConstants.KEY_N);
                context.waitTicks(3);
                run(world, "tp @s ~4 ~ ~4");
                context.waitTicks(3);
                context.getInput().pressKey(InputConstants.KEY_N);
                context.waitTicks(3);
                run(world, "tp @s ~-4 ~ ~-20");
                context.waitTicks(60);
            }
            case "pulse" -> {
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitTicks(10);
                context.getInput().setCursorPos(500, 300);
                context.getInput().pressMouse(1);
                context.waitTicks(3);
                context.takeScreenshot("look-pulse-now");
            }
            case "backdrop" -> picture(context, module);
            case "frames" -> {
                picture(context, module);
                run(world, "item replace entity @s weapon.mainhand with map");
                context.waitTicks(3);
                context.getInput().pressMouse(3);
                context.waitTicks(5);
                run(world, "fill ~-1 ~ ~4 ~1 ~2 ~4 oak_planks");
                run(
                        world,
                        "summon item_frame ~ ~1 ~3 {Facing:2b,Item:{id:\"filled_map\",count:1,components:{map_id:0}}}");
                context.waitTicks(10);
            }
            default -> {}
        }
        if (module == Modules.GAIT || module.id().equals("trail") || module.id().equals("steps")) {
            context.getInput().holdKey(InputConstants.KEY_A);
        } else if (module == Modules.EMOTES) {
            context.runOnClient(client -> {
                for (Option option : module.options()) {
                    if (option instanceof Level wait) {
                        wait.place(0);
                    }
                }
                client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            });
            context.waitTicks(110);
        } else if (module == Modules.TOTEM) {
            run(world, "gamemode survival");
            run(world, "kill @e[type=husk]");
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(25);
        } else if (module == Modules.TARGET) {
            // Until they stop.
            context.waitTicks(15);
            run(
                    world,
                    "summon husk ~ ~ ~2.4 {NoAI:1b,Rotation:[180f,0f],Health:500f,attributes:[{id:\"max_health\",base:500d}]}");
            context.waitTicks(4);
        }
    }
}
