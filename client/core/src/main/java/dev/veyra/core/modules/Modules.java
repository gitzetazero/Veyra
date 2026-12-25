// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.VeyraClient;
import dev.veyra.core.ui.Canvas;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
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
    private static final Effects EFFECTS = new Effects();

    public static final List<Module> ALL =
            List.of(new Fps(), new Coords(), new Ping(), new Keys(), CLICKS, new Armor(), EFFECTS, ZOOM);

    /** The ones that are on and show something. Only these take any work. */
    private static List<HudModule> shown = List.of();

    private static Path file;
    private static boolean moving;

    private Modules() {}

    public static void start(Path settings) {
        file = settings;
        try {
            Settings saved = Settings.read(file);
            for (Module module : ALL) {
                module.turn(saved.on().contains(module.id()));
                if (module instanceof HudModule hud) {
                    hud.place(saved.places().get(module.id()));
                }
            }
        } catch (IOException err) {
            VeyraClient.LOG.warn("The modules' settings could not be read", err);
        }
        list();
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, VeyraClient.id("modules"), Modules::draw);
        // The game's own icons would be behind VEYRA's list of effects.
        HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, game -> graphics -> {
            if (!EFFECTS.on()) {
                game.extractRenderState(graphics);
            }
        });
    }

    public static void turn(Module module, boolean on) {
        module.turn(on);
        list();
    }

    public static void save() {
        try {
            List<String> on = ALL.stream().filter(Module::on).map(Module::id).toList();
            new Settings(
                            on,
                            ALL.stream()
                                    .filter(HudModule.class::isInstance)
                                    .map(HudModule.class::cast)
                                    .collect(Collectors.toMap(Module::id, HudModule::place)))
                    .write(file);
        } catch (IOException err) {
            VeyraClient.LOG.warn("The modules' settings could not be saved", err);
        }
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
        LocalPlayer player = client.player;
        if (player != null) {
            for (HudModule module : shown) {
                module.tick(client, player);
            }
        }
    }

    private static void list() {
        shown = ALL.stream()
                .filter(Module::on)
                .filter(HudModule.class::isInstance)
                .map(HudModule.class::cast)
                .toList();
        Minecraft client = Minecraft.getInstance();
        if (client != null) {
            tick(client);
        }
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
