// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.veyra.core.menu.Chime;
import dev.veyra.core.menu.Stage;
import dev.veyra.core.modules.Preset;
import dev.veyra.core.modules.Presets;
import dev.veyra.core.screen.ModulesScreen;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Takes the pictures that the game shows of each preset. It only does it for whoever makes them, with
 * `VEYRA_PHOTOS=all` or the presets that are wanted. They go in `assets/veyra/photos`, as JPEG and half as large.
 */
public final class PhotosTest implements FabricClientGameTest {
    static final String WANTED = System.getenv("VEYRA_PHOTOS");

    /** Where a preset looks its best, where to look at, and what to put there before. */
    private record Place(int x, int z, int turn, int front, String... before) {}

    private static final Map<String, Place> PLACES = Map.ofEntries(
            Map.entry("aurora", new Place(0, -1952, 215, 155)),
            Map.entry(
                    "sakura",
                    new Place(-398, -672, 270, 155, "place feature cherry ~7 ~ ~5", "place feature cherry ~10 ~ ~-7")),
            Map.entry("void", new Place(288, 244, 180, -155)),
            Map.entry("embers", new Place(672, 1194, 0, -155)),
            Map.entry("ice", new Place(508, -2756, 125, 155)),
            Map.entry(
                    "neon",
                    new Place(
                            512,
                            -2740,
                            0,
                            155,
                            "fill ~-34 ~-1 ~-14 ~34 ~-1 ~34 gray_concrete",
                            "fill ~-16 ~ ~20 ~-10 ~18 ~26 black_concrete",
                            "fill ~-13 ~2 ~19 ~-13 ~16 ~19 sea_lantern",
                            "fill ~-6 ~ ~26 ~1 ~30 ~32 gray_concrete",
                            "fill ~-4 ~4 ~25 ~-4 ~28 ~25 pearlescent_froglight",
                            "fill ~-1 ~4 ~25 ~-1 ~28 ~25 pearlescent_froglight",
                            "fill ~7 ~ ~18 ~13 ~14 ~24 black_concrete",
                            "fill ~9 ~3 ~17 ~11 ~3 ~17 sea_lantern",
                            "fill ~9 ~7 ~17 ~11 ~7 ~17 sea_lantern",
                            "fill ~9 ~11 ~17 ~11 ~11 ~17 sea_lantern",
                            "fill ~17 ~ ~26 ~23 ~22 ~32 gray_concrete",
                            "fill ~20 ~2 ~25 ~20 ~20 ~25 pearlescent_froglight")),
            Map.entry("golden", new Place(288, 256, 280, 155)),
            Map.entry(
                    "noir",
                    new Place(
                            800,
                            -672,
                            0,
                            155,
                            "fill ~-6 ~-1 ~-9 ~6 ~-1 ~4 stone_bricks",
                            "fill ~-6 ~ ~-9 ~6 ~3 ~4 air")),
            Map.entry("blood", new Place(704, -672, 0, 155)),
            Map.entry(
                    "forest",
                    new Place(
                            800,
                            -672,
                            270,
                            155,
                            "fill ~-6 ~-1 ~-9 ~9 ~-1 ~6 grass_block",
                            "fill ~-6 ~ ~-9 ~9 ~3 ~6 air",
                            "fill ~4 ~ ~2 ~7 ~ ~4 fern",
                            "fill ~3 ~ ~-4 ~6 ~ ~-3 short_grass",
                            "place feature huge_red_mushroom ~8 ~ ~-6")),
            Map.entry("candy", new Place(-896, -32, 90, -155)),
            Map.entry("duel", new Place(-1219, -1210, 75, 155)));

    @Override
    public void runTest(ClientGameTestContext context) {
        if (WANTED == null) {
            return;
        }
        context.getInput().resizeWindow(1920, 1080);
        context.runOnClient(client -> {
            client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            client.options.renderDistance().set(8);
        });
        if (WANTED.contains("readme")) {
            context.runOnClient(client -> Stage.alone = true);
            context.waitFor(client -> Chime.played().contains("name"), 400);
            context.getInput().setCursorPos(960, 180);
            context.waitTicks(10);
            context.takeScreenshot("readme-menu");
        }
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(state -> {
                    state.setSeed("veyra");
                    state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                })
                .create()) {
            for (String rule : List.of(
                    "send_command_feedback",
                    "show_advancement_messages",
                    "advance_time",
                    "advance_weather",
                    "spawn_mobs")) {
                world.getServer().runCommand("gamerule " + rule + " false");
            }
            world.getServer().runCommand("item replace entity @p weapon.mainhand with diamond_sword");
            world.getServer().runCommand("attribute @p camera_distance base set 2.9");
            context.runOnClient(client -> client.gui.hud.toggle());
            for (Preset preset : Presets.all()) {
                if (WANTED.equals("all") || List.of(WANTED.split(",")).contains(preset.id())) {
                    photograph(context, world, preset);
                }
            }
            if (WANTED.contains("readme")) {
                context.getInput().pressKey(InputConstants.KEY_RSHIFT);
                context.waitForScreen(ModulesScreen.class);
                Clicks.on(context, "Presets");
                context.getInput().setCursorPos(960, 1060);
                context.waitTicks(30);
                context.takeScreenshot("readme-presets");
            }
        }
    }

    private static void photograph(ClientGameTestContext context, TestSingleplayerContext world, Preset preset) {
        Place place = PLACES.get(preset.id());
        int ground = world.getServer().computeOnServer(server -> {
            var level = server.overworld();
            level.getChunk(place.x >> 4, place.z >> 4);
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, place.x, place.z);
        });
        run(world, "time set 3000");
        String here = "tp @s " + (place.x + 0.5) + " " + ground + " " + (place.z + 0.5) + " ";
        run(world, here + place.turn + " 6");
        context.waitTicks(20);
        for (String step : place.before) {
            run(world, "positioned " + place.x + " " + ground + " " + place.z + " run " + step);
        }
        run(world, here + place.turn + " 6");
        ready(context, world, 200);
        context.runOnClient(client -> {
            Presets.use(preset);
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        context.waitTicks(40);
        walk(context, 14);
        keep(context, preset, 0);

        run(world, here + (place.turn + place.front) + " 4");
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        ready(context, world, 40);
        walk(context, 8);
        keep(context, preset, 1);

        run(world, here + place.turn + " 8");
        context.runOnClient(client -> {
            client.options.setCameraType(CameraType.FIRST_PERSON);
            // The hand goes with the rest of what is over the game.
            client.gui.hud.toggle();
            client.gui.hud.getChat().clearMessages(true);
        });
        run(
                world,
                "execute rotated ~ 0 run summon husk ^ ^0.2 ^3 {NoAI:1b,NoGravity:1b,Silent:1b,Tags:[\"photo\"],"
                        + "Health:200f,attributes:[{id:\"max_health\",base:200}]}");
        world.getServer().runCommand("execute as @e[tag=photo] at @s run tp @s ~ ~ ~ facing entity @p");
        ready(context, world, 40);
        context.waitTicks(20);
        for (int i = 0; i < 3; i++) {
            context.getInput().pressMouse(1);
            context.waitTicks(i < 2 ? 12 : 7);
        }
        keep(context, preset, 2);
        context.runOnClient(client -> client.gui.hud.toggle());
        world.getServer().runCommand("kill @e[tag=photo]");
    }

    private static void run(TestSingleplayerContext world, String command) {
        world.getServer()
                .runCommand("execute as @p at @s " + (command.startsWith("positioned") ? "" : "run ") + command);
    }

    private static void walk(ClientGameTestContext context, int ticks) {
        context.getInput().holdKeyFor(options -> options.keyUp, ticks);
    }

    private static void ready(ClientGameTestContext context, TestSingleplayerContext world, int most) {
        context.waitTicks(5);
        try {
            world.getConnection().waitForChunksRender(false, most);
        } catch (AssertionError slow) {
            // What is missing is far away.
        }
    }

    private static void keep(ClientGameTestContext context, Preset preset, int which) {
        context.takeScreenshot("photo-" + preset.id() + "-" + which);
    }
}
