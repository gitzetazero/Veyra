// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.option.Option;
import dev.veyra.core.option.Tint;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Films the visuals for the website, each with it and without it. It only does it for whoever makes them, with
 * `VEYRA_FILM=all` or the ones that are wanted, and leaves every picture of them in `VEYRA_FILM_TO`.
 */
public final class WebTest implements FabricClientGameTest {
    static final String WANTED = System.getenv("VEYRA_FILM");
    private static final long TICK = 50_000_000;

    /**
     * @param modules what is on, as in `presets.json`
     * @param always what is also on without it
     * @param before what to put there first
     * @param during what the player does: a letter and the tick when it starts, and `-` and when it ends if it has one
     */
    private record Film(
            String id,
            int x,
            int z,
            int turn,
            int down,
            CameraType view,
            double far,
            int hour,
            String modules,
            String always,
            List<String> before,
            List<String> during) {}

    private static final CameraType BACK = CameraType.THIRD_PERSON_BACK;
    private static final CameraType FRONT = CameraType.THIRD_PERSON_FRONT;
    private static final CameraType EYES = CameraType.FIRST_PERSON;
    private static final List<String> CITY = List.of(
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
            "fill ~20 ~2 ~25 ~20 ~20 ~25 pearlescent_froglight");
    private static final List<String> SNOW = List.of("fill ~-24 ~-1 ~-24 ~24 ~-1 ~24 snow_block");
    private static final List<String> PLAZA =
            List.of("fill ~-6 ~-1 ~-9 ~6 ~-1 ~5 stone_bricks", "fill ~-6 ~ ~-9 ~6 ~3 ~5 air");

    private static final List<Film> FILMS = List.of(
            new Film(
                    "ground",
                    512,
                    -2740,
                    0,
                    8,
                    BACK,
                    3.4,
                    22,
                    "{'ground':{'ground':'grid','color':'rose'}}",
                    "{'sky':{'sky':'nebula','color':'rose','light':70}}",
                    CITY,
                    List.of("w10-60")),
            new Film(
                    "water",
                    288,
                    262,
                    285,
                    6,
                    EYES,
                    4,
                    23,
                    "{'water':{'color':'aurora'}}",
                    "{'sky':{'sky':'aurora','color':'aurora','light':110}}",
                    List.of(),
                    List.of()),
            new Film(
                    "weather",
                    0,
                    -1952,
                    215,
                    -6,
                    EYES,
                    4,
                    23,
                    "{'weather':{'weather':'meteors','color':'ice','amount':150}}",
                    "{}",
                    SNOW,
                    List.of()),
            new Film(
                    "rays",
                    800,
                    -664,
                    300,
                    -4,
                    EYES,
                    4,
                    7,
                    "{'rays':{'color':'gold','amount':110}}",
                    "{}",
                    List.of(),
                    List.of()),
            new Film(
                    "body",
                    288,
                    244,
                    335,
                    4,
                    FRONT,
                    2.7,
                    0,
                    "{'body':{'body':'galaxy','color':'violet'}}",
                    "{'sky':{'sky':'nebula','color':'violet'}}",
                    List.of(),
                    List.of()),
            new Film(
                    "trail",
                    0,
                    -1952,
                    215,
                    12,
                    BACK,
                    3.6,
                    9,
                    "{'trail':{'trail':'ribbons','color':'aurora','length':150}}",
                    "{}",
                    SNOW,
                    List.of("w4-66", "s4-66")),
            new Film(
                    "ripples",
                    800,
                    -668,
                    0,
                    22,
                    BACK,
                    3.2,
                    9,
                    "{'ripples':{'ripple':'flower','color':'rose','size':120}}",
                    "{}",
                    PLAZA,
                    List.of("j8", "j30", "j52")),
            new Film(
                    "pet",
                    800,
                    -668,
                    155,
                    8,
                    FRONT,
                    3,
                    9,
                    "{'pet':{'pet':'dragon','color':'lime','size':130},'hat':{'hat':'crown','color':'gold'}}",
                    "{}",
                    PLAZA,
                    List.of("w20-34")),
            new Film(
                    "wings",
                    672,
                    1194,
                    0,
                    6,
                    BACK,
                    3.6,
                    18,
                    "{'wings':{'color':'ember'}}",
                    "{'sky':{'sky':'silk','color':'ember'}}",
                    List.of(),
                    List.of()),
            new Film(
                    "blade",
                    800,
                    -668,
                    20,
                    6,
                    EYES,
                    4,
                    9,
                    "{'swords':{'sword':'katana','color':'ice'},'blade':{'color':'ice'}}",
                    "{}",
                    PLAZA,
                    List.of("a10", "a26", "a42", "a58")),
            new Film(
                    "target",
                    288,
                    244,
                    180,
                    8,
                    EYES,
                    4,
                    0,
                    "{'target':{'target':'helix','color':'rose'},'hits':{'hit':'stars','color':'rose','amount':150},"
                            + "'hurt':{'color':'violet'}}",
                    "{'sky':{'sky':'nebula','color':'violet'}}",
                    List.of("summon husk ~ ~0.2 ~-3 {NoAI:1b,NoGravity:1b,Silent:1b,Tags:[\"photo\"],Health:200f,"
                            + "attributes:[{id:\"max_health\",base:200}]}"),
                    List.of("a12", "a28", "a44", "a60")),
            new Film(
                    "kills",
                    800,
                    -668,
                    0,
                    6,
                    EYES,
                    4,
                    20,
                    "{'kills':{'kill':'beam','color':'aurora','size':120}}",
                    "{}",
                    List.of(
                            "fill ~-6 ~-1 ~-9 ~6 ~-1 ~5 stone_bricks",
                            "fill ~-6 ~ ~-9 ~6 ~3 ~5 air",
                            "summon husk ~ ~ ~3 {NoAI:1b,Silent:1b,Tags:[\"photo\"],Health:1f,Rotation:[180f,0f]}"),
                    List.of("a14")),
            new Film(
                    "crystals",
                    288,
                    244,
                    180,
                    4,
                    EYES,
                    4,
                    22,
                    "{'crystals':{'crystal':'gem','color':'violet'}}",
                    "{}",
                    List.of("summon end_crystal ~ ~0.6 ~-4 {ShowBottom:0b,Tags:[\"photo\"]}"),
                    List.of()),
            new Film(
                    "totem",
                    672,
                    1194,
                    0,
                    6,
                    BACK,
                    3.6,
                    20,
                    "{'totem':{'totem':'phoenix','color':'ember'}}",
                    "{}",
                    List.of(),
                    List.of("t10")),
            new Film(
                    "grade",
                    704,
                    -672,
                    5,
                    0,
                    EYES,
                    4,
                    9,
                    "{'grade':{'grade':'dream','strength':100,'glow':110}}",
                    "{}",
                    List.of(),
                    List.of()),
            new Film(
                    "shards",
                    800,
                    -668,
                    0,
                    18,
                    EYES,
                    4,
                    9,
                    "{'shards':{'amount':150}}",
                    "{}",
                    List.of(
                            "fill ~-6 ~-1 ~-9 ~6 ~-1 ~5 stone_bricks",
                            "fill ~-6 ~ ~-9 ~6 ~3 ~5 air",
                            "fill ~-1 ~ ~2 ~1 ~1 ~2 amethyst_block"),
                    List.of("a12", "a24", "a36", "a48", "a60")));

    private static final int LONG = 72;
    private static final ExecutorService SAVING = Executors.newFixedThreadPool(4);

    /** What to do with every picture, when the next one begins. */
    private static Runnable drawn = () -> {};

    @Override
    public void runTest(ClientGameTestContext context) {
        if (WANTED == null) {
            return;
        }
        Path to = Path.of(System.getenv("VEYRA_FILM_TO"));
        context.getInput().resizeWindow(1920, 1080);
        LevelExtractionEvents.END_EXTRACTION.register(extracted -> drawn.run());
        context.runOnClient(client -> {
            client.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            client.options.renderDistance().set(8);
        });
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
                    "spawn_mobs",
                    "mob_drops")) {
                world.getServer().runCommand("gamerule " + rule + " false");
            }
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.gui.hud.getChat().clearMessages(true);
            });
            if (List.of(WANTED.split(",")).contains("layers")) {
                layers(context, world, to.resolve("layers"));
            }
            for (Film film : FILMS) {
                if (WANTED.equals("all") || List.of(WANTED.split(",")).contains(film.id)) {
                    film(context, world, film, to);
                }
            }
        }
    }

    private static int go(
            ClientGameTestContext context, TestSingleplayerContext world, int x, int z, int turn, int down) {
        int ground = world.getServer().computeOnServer(server -> {
            var level = server.overworld();
            level.getChunk(x >> 4, z >> 4);
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        });
        run(world, "tp @s " + (x + 0.5) + " " + ground + " " + (z + 0.5) + " " + turn + " " + down);
        return ground;
    }

    private static void ready(ClientGameTestContext context, TestSingleplayerContext world, int most) {
        context.waitTicks(8);
        try {
            world.getConnection().waitForChunksRender(false, most);
        } catch (AssertionError slow) {
            // What is missing is far away.
        }
    }

    private static void film(ClientGameTestContext context, TestSingleplayerContext world, Film film, Path to) {
        for (boolean on : new boolean[] {false, true}) {
            context.runOnClient(client -> {
                Modules.ALL.forEach(module -> Modules.turn(module, false));
                client.options.setCameraType(film.view);
            });
            run(world, "attribute @s camera_distance base set " + film.far);
            run(world, "clear @s");
            run(world, "kill @e[type=!player,distance=..60]");
            run(world, "time set " + Math.floorMod((film.hour - 6) * 1000, 24000));
            int ground = go(context, world, film.x, film.z, film.turn, film.down);
            context.waitTicks(10);
            for (String step : film.before) {
                world.getServer()
                        .runCommand("execute positioned " + (film.x + 0.5) + " " + ground + " " + (film.z + 0.5)
                                + " run " + step);
            }
            go(context, world, film.x, film.z, film.turn, film.down);
            if (film.during.stream().anyMatch(what -> what.startsWith("a")) || film.id.equals("ripples")) {
                run(world, "item replace entity @s weapon.mainhand with diamond_sword");
            }
            context.runOnClient(client -> {
                use(film.always);
                if (on) {
                    use(film.modules);
                }
            });
            boolean hand = film.view == EYES && !film.during.isEmpty();
            if (hand) {
                context.runOnClient(client -> client.gui.hud.toggle());
            }
            ready(context, world, 200);
            context.waitTicks(30);
            roll(context, world, film, to.resolve(film.id + (on ? "-on" : "-off")));
            if (hand) {
                context.runOnClient(client -> client.gui.hud.toggle());
            }
        }
    }

    /**
     * With a clock of its own, that goes on by the same time with every picture that is drawn. Only what draws has it: the
     * server would wait for ever.
     */
    private static void roll(ClientGameTestContext context, TestSingleplayerContext world, Film film, Path to) {
        long real = System.nanoTime();
        AtomicLong clock = new AtomicLong(Util.getNanos());
        long apart = clock.get() - real;
        context.runOnClient(client -> {
            Thread drawing = Thread.currentThread();
            Util.setTimeSource(() -> Thread.currentThread() == drawing ? clock.get() : System.nanoTime() + apart);
            // The first time it finds what was drawn before.
            int[] frame = {-1};
            drawn = () -> {
                clock.addAndGet(TICK / 2);
                int number = frame[0]++;
                if (number < 0 || number >= 2 * LONG) {
                    return;
                }
                Path file = to.resolve(String.format("%04d.png", number));
                Screenshot.takeScreenshot(
                        client.gameRenderer.mainRenderTarget(),
                        2,
                        image -> SAVING.execute(() -> {
                            try (image) {
                                Files.createDirectories(file.getParent());
                                image.writeToFile(file);
                            } catch (IOException e) {
                                throw new UncheckedIOException(e);
                            }
                        }));
            };
        });
        try {
            for (int tick = 0; tick < LONG + 4; tick++) {
                act(context, world, film, tick);
                context.waitTick();
            }
        } finally {
            // From where it is on, or the game would go back in time.
            long gone = clock.get() - System.nanoTime();
            context.runOnClient(client -> {
                drawn = () -> {};
                Util.setTimeSource(() -> System.nanoTime() + gone);
            });
        }
        System.out.println("FILMED " + to.getFileName() + " in " + (System.nanoTime() - real) / 1_000_000 + " ms");
    }

    private static void act(ClientGameTestContext context, TestSingleplayerContext world, Film film, int tick) {
        for (String what : film.during) {
            String[] when = what.substring(1).split("-");
            boolean starts = Integer.parseInt(when[0]) == tick;
            boolean ends = when.length > 1 && Integer.parseInt(when[1]) == tick;
            if (!starts && !ends) {
                continue;
            }
            var input = context.getInput();
            switch (what.charAt(0)) {
                case 'w' -> hold(context, starts, options -> options.keyUp);
                case 's' -> hold(context, starts, options -> options.keySprint);
                case 'j' -> input.pressKey(options -> options.keyJump);
                case 'a' -> input.pressMouse(1);
                case 't' -> context.runOnClient(client -> client.level.broadcastEntityEvent(client.player, (byte) 35));
                default -> throw new AssertionError(what);
            }
        }
    }

    private static void hold(
            ClientGameTestContext context,
            boolean starts,
            java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> key) {
        if (starts) {
            context.getInput().holdKey(key);
        } else {
            context.getInput().releaseKey(key);
        }
    }

    private static void use(String text) {
        JsonObject modules = JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
        for (Module module : Modules.ALL) {
            if (modules.get(module.id()) instanceof JsonObject chosen) {
                for (Option option : module.options()) {
                    option.reset();
                    if (chosen.has(option.id())) {
                        option.load(
                                option instanceof Tint
                                        ? Tint.named(chosen.get(option.id()).getAsString())
                                        : chosen.get(option.id()));
                    }
                }
                Modules.turn(module, true);
            }
        }
    }

    /** One place in pieces, to put it together in the browser: see `site/assets/client`. */
    private static void layers(ClientGameTestContext context, TestSingleplayerContext world, Path to) {
        run(world, "attribute @s camera_distance base set 3.8");
        int ground = go(context, world, 0, -1952, 215, 3);
        ready(context, world, 200);
        world.getServer()
                .runCommand(
                        "execute positioned 0.5 " + ground + " -1951.5 run fill ~-24 ~-1 ~-24 ~24 ~-1 ~24 snow_block");
        context.runOnClient(client -> client.options.setCameraType(BACK));
        ready(context, world, 200);
        for (String light : List.of("day", "night")) {
            run(world, "time set " + (light.equals("day") ? 3000 : 18000));
            run(world, "effect clear @s");
            context.runOnClient(client -> client.options.entityShadows().set(true));
            context.waitTicks(20);
            shot(context, to, light + "-shadow");
            context.runOnClient(client -> client.options.entityShadows().set(false));
            shot(context, to, light + "-player");
            for (String color : List.of("rose", "lime", "gold", "white")) {
                context.runOnClient(client -> use("{'sky':{'sky':'nebula','color':'" + color + "','light':200}}"));
                shot(context, to, light + "-sky-" + color);
            }
            context.runOnClient(client -> Modules.ALL.forEach(module -> Modules.turn(module, false)));
            run(world, "effect give @s invisibility infinite 0 true");
            context.waitTicks(5);
            shot(context, to, light + "-empty");
        }
        context.runOnClient(client -> {
            Camera camera = client.gameRenderer.mainCamera();
            System.out.println("CAMERA " + camera.position() + " " + camera.yRot() + " " + camera.xRot() + " "
                    + camera.getFov() + " PLAYER " + client.player.position() + " " + client.player.yBodyRot);
        });
        run(world, "effect clear @s");
    }

    private static void shot(ClientGameTestContext context, Path to, String name) {
        context.takeScreenshot(
                TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(to));
    }

    private static void run(TestSingleplayerContext world, String command) {
        world.getServer().runCommand("execute as @p at @s run " + command);
    }
}
