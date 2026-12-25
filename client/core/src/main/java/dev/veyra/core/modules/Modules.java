// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.google.gson.JsonElement;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.body.Cape;
import dev.veyra.core.body.Emotes;
import dev.veyra.core.body.Looks;
import dev.veyra.core.body.Walk;
import dev.veyra.core.option.Option;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.visual.Alert;
import dev.veyra.core.visual.Arrival;
import dev.veyra.core.visual.Backdrop;
import dev.veyra.core.visual.Blade;
import dev.veyra.core.visual.Blur;
import dev.veyra.core.visual.BodyLight;
import dev.veyra.core.visual.Bright;
import dev.veyra.core.visual.Clean;
import dev.veyra.core.visual.Crystals;
import dev.veyra.core.visual.Daytime;
import dev.veyra.core.visual.Ding;
import dev.veyra.core.visual.Flights;
import dev.veyra.core.visual.Focus;
import dev.veyra.core.visual.Frames;
import dev.veyra.core.visual.Fuse;
import dev.veyra.core.visual.Grade;
import dev.veyra.core.visual.Ground;
import dev.veyra.core.visual.Halo;
import dev.veyra.core.visual.HandEcho;
import dev.veyra.core.visual.HandFire;
import dev.veyra.core.visual.HandLight;
import dev.veyra.core.visual.Hat;
import dev.veyra.core.visual.Hits;
import dev.veyra.core.visual.HurtTint;
import dev.veyra.core.visual.Kills;
import dev.veyra.core.visual.Loot;
import dev.veyra.core.visual.Mist;
import dev.veyra.core.visual.Motes;
import dev.veyra.core.visual.Orbit;
import dev.veyra.core.visual.Outline;
import dev.veyra.core.visual.Pet;
import dev.veyra.core.visual.Pulse;
import dev.veyra.core.visual.Quiet;
import dev.veyra.core.visual.Rays;
import dev.veyra.core.visual.Ripples;
import dev.veyra.core.visual.Shards;
import dev.veyra.core.visual.Sky;
import dev.veyra.core.visual.Steps;
import dev.veyra.core.visual.Straight;
import dev.veyra.core.visual.Swords;
import dev.veyra.core.visual.Target;
import dev.veyra.core.visual.Tone;
import dev.veyra.core.visual.Totem;
import dev.veyra.core.visual.Trail;
import dev.veyra.core.visual.Visuals;
import dev.veyra.core.visual.Water;
import dev.veyra.core.visual.Waypoints;
import dev.veyra.core.visual.Weather;
import dev.veyra.core.visual.Wings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

/** Every module of VEYRA. All of them are off until the player turns them on. */
public final class Modules {
    public static final Clicks CLICKS = new Clicks();
    public static final Zoom ZOOM = new Zoom();
    public static final Hand HAND = new Hand();
    public static final Sky SKY = new Sky();
    public static final Daytime DAYTIME = new Daytime();
    public static final Ground GROUND = new Ground();
    public static final Water WATER = new Water();
    public static final Weather WEATHER = new Weather();
    public static final Mist MIST = new Mist();
    public static final Bright BRIGHT = new Bright();
    public static final Tone TONE = new Tone();
    public static final Rays RAYS = new Rays();
    public static final HandLight HAND_LIGHT = new HandLight();
    public static final HandFire HAND_FIRE = new HandFire();
    public static final HandEcho HAND_ECHO = new HandEcho();
    public static final Blade BLADE = new Blade();
    public static final Grade GRADE = new Grade();
    public static final Blur BLUR = new Blur();
    public static final Focus FOCUS = new Focus();
    public static final Clean CLEAN = new Clean();
    public static final Swing SWING = new Swing();
    public static final OldBlock OLD_BLOCK = new OldBlock();
    public static final Sight SIGHT = new Sight();
    public static final Follow FOLLOW = new Follow();
    public static final Outline OUTLINE = new Outline();
    public static final Hits HITS = new Hits();
    public static final Kills KILLS = new Kills();
    public static final HurtTint HURT = new HurtTint();
    public static final Walk GAIT = new Walk();
    public static final Emotes EMOTES = new Emotes();
    public static final Cape CAPE = new Cape();
    public static final Looks LOOKS = new Looks();
    public static final BodyLight BODY_LIGHT = new BodyLight();
    public static final Hat HAT = new Hat();
    public static final Target TARGET = new Target();
    public static final Totem TOTEM = new Totem();
    public static final Crystals CRYSTALS = new Crystals();
    public static final Fuse FUSE = new Fuse();
    public static final Loot LOOT = new Loot();
    public static final Straight STRAIGHT = new Straight();
    public static final Frames FRAMES = new Frames();
    public static final Quiet QUIET = new Quiet();
    public static final Ding DING = new Ding();
    public static final Swords SWORDS = new Swords();
    public static final Talk TALK = new Talk();
    public static final Windows WINDOWS = new Windows();
    public static final Pulse PULSE = new Pulse();
    public static final Backdrop BACKDROP = new Backdrop();
    private static final Rival RIVAL = new Rival();
    private static final Alert ALERT = new Alert();
    private static final HypixelScore HYPIXEL_SCORE = new HypixelScore();
    private static final HypixelChat HYPIXEL_CHAT = new HypixelChat();
    private static final Effects EFFECTS = new Effects();
    private static final Crosshair CROSSHAIR = new Crosshair();

    /** In the order in which the menu shows them. */
    public static final List<Module> ALL = List.of(
            SKY,
            DAYTIME,
            WEATHER,
            GROUND,
            WATER,
            RAYS,
            MIST,
            TONE,
            BRIGHT,
            new Motes(),
            CRYSTALS,
            FUSE,
            LOOT,
            new Shards(),
            new Flights(),
            STRAIGHT,
            FRAMES,
            QUIET,
            BODY_LIGHT,
            CAPE,
            new Wings(),
            new Halo(),
            HAT,
            new Trail(),
            new Ripples(),
            new Steps(),
            new Arrival(),
            new Pet(),
            new Orbit(),
            EMOTES,
            GAIT,
            LOOKS,
            OUTLINE,
            HITS,
            TARGET,
            KILLS,
            TOTEM,
            HURT,
            DING,
            SWORDS,
            HAND_LIGHT,
            HAND_FIRE,
            HAND_ECHO,
            BLADE,
            SWING,
            OLD_BLOCK,
            HAND,
            GRADE,
            BLUR,
            FOCUS,
            CLEAN,
            ALERT,
            TALK,
            WINDOWS,
            PULSE,
            BACKDROP,
            CROSSHAIR,
            CLICKS,
            new Keys(),
            new Armor(),
            new Reach(),
            new Combo(),
            new Charge(),
            RIVAL,
            new Supplies(),
            new Fps(),
            new Ping(),
            new Coords(),
            new Waypoints(),
            EFFECTS,
            ZOOM,
            SIGHT,
            FOLLOW,
            new HypixelGame(),
            new HypixelLoot(),
            HYPIXEL_SCORE,
            HYPIXEL_CHAT);

    /** The ones that are on and show something. Only these take any work. */
    private static List<HudModule> shown = List.of();

    private static Path file;
    private static boolean moving;

    private Modules() {}

    public static void start(Path settings) {
        file = settings;
        try {
            take(Settings.read(file));
        } catch (IOException err) {
            VeyraClient.LOG.warn("The modules' settings could not be read", err);
        }
        list();
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, VeyraClient.id("modules"), Modules::draw);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, VeyraClient.id("alert"), graphics -> {
            Minecraft client = Minecraft.getInstance();
            if (ALERT.on() && client.player != null) {
                Canvas canvas = Canvas.begin(graphics);
                ALERT.draw(
                        canvas,
                        client.player,
                        client.getWindow().getWidth(),
                        client.getWindow().getHeight());
                canvas.end();
            }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, game -> graphics -> {
            Minecraft client = Minecraft.getInstance();
            if (!CROSSHAIR.on() || client.player == null) {
                game.extractRenderState(graphics);
                return;
            }
            Canvas canvas = Canvas.begin(graphics);
            CROSSHAIR.draw(client, client.player, canvas);
            canvas.end();
        });
        Visuals.start();
        Fight.start();
        Hypixel.start();
        // The game's own icons would be behind VEYRA's list of effects.
        HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, game -> graphics -> {
            if (!EFFECTS.on()) {
                game.extractRenderState(graphics);
            }
        });
    }

    static void take(Settings saved) {
        for (Module module : ALL) {
            module.turn(saved.on().contains(module.id()));
            module.star(saved.stars().contains(module.id()));
            Map<String, JsonElement> chosen = saved.options().getOrDefault(module.id(), Map.of());
            for (Option option : module.options()) {
                JsonElement value = chosen.get(option.id());
                if (value != null) {
                    option.load(value);
                }
            }
            if (module instanceof HudModule hud) {
                hud.place(saved.places().get(module.id()));
            }
        }
    }

    /** Many of them have changed together. */
    static void changed() {
        list();
        save();
    }

    public static void turn(Module module, boolean on) {
        module.turn(on);
        list();
        Minecraft client = Minecraft.getInstance();
        if (module == STRAIGHT && client != null && client.level != null) {
            // The blocks that are already there have to be drawn again.
            client.levelExtractor.allChanged();
        }
    }

    public static void save() {
        try {
            now().write(file);
        } catch (IOException err) {
            VeyraClient.LOG.warn("The modules' settings could not be saved", err);
        }
    }

    /** Everything as it is chosen now. */
    static Settings now() {
        Map<String, Map<String, JsonElement>> options = new TreeMap<>();
        for (Module module : ALL) {
            Map<String, JsonElement> chosen = new TreeMap<>();
            module.options().forEach(option -> chosen.put(option.id(), option.save()));
            if (!chosen.isEmpty()) {
                options.put(module.id(), chosen);
            }
        }
        return new Settings(
                names(Module::on),
                names(Module::star),
                ALL.stream()
                        .filter(HudModule.class::isInstance)
                        .map(HudModule.class::cast)
                        .collect(Collectors.toMap(Module::id, HudModule::place)),
                options);
    }

    private static List<String> names(Predicate<Module> which) {
        return ALL.stream().filter(which).map(Module::id).toList();
    }

    /** Something that Hypixel says. Returns whether it goes to the chat. */
    static boolean hypixel(String text) {
        if (HYPIXEL_SCORE.on()) {
            HYPIXEL_SCORE.hear(text, Minecraft.getInstance().getUser().getName());
        }
        return !HYPIXEL_CHAT.on() || !HYPIXEL_CHAT.hides(text);
    }

    /** Whether a module can be used where the player is. */
    public static boolean here(Module module) {
        return module.category() != Category.HYPIXEL || Hypixel.here();
    }

    public static List<HudModule> shown() {
        return shown;
    }

    /** While the player moves them, modules without anything to say show an example. */
    public static void moving(boolean now) {
        moving = now;
    }

    static boolean moving() {
        return moving;
    }

    public static void tick(Minecraft client) {
        Visuals.tick(client);
        Fight.tick(client);
        if (Hypixel.changed(client)) {
            list();
        }
        look(client);
    }

    /** Lets the ones that say something look at what has changed. */
    private static void look(Minecraft client) {
        LocalPlayer player = client.player;
        if (player != null) {
            for (HudModule module : shown) {
                module.tick(client, player);
            }
        }
    }

    private static void list() {
        shown = ALL.stream()
                .filter(module -> module.on() && here(module))
                .filter(HudModule.class::isInstance)
                .map(HudModule.class::cast)
                .toList();
        Minecraft client = Minecraft.getInstance();
        if (client != null) {
            look(client);
        }
        Visuals.list();
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (shown.isEmpty()
                || player == null
                || client.gui.hud.getDebugOverlay().showDebugScreen()) {
            return;
        }
        Canvas canvas = Canvas.begin(graphics);
        for (HudModule module : shown) {
            module.show(client, player, canvas);
        }
        canvas.end();
    }
}
