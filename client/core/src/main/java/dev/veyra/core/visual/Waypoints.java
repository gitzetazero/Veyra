// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Places that the player wants to find again. Their light is seen from far away. */
public final class Waypoints extends Visual implements Stage {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MOST = 64;

    /** Nearer than this and the key takes the place away. */
    private static final double NEAR = 4;

    /** Farther than this and it is drawn here, as large as it would be seen there. */
    private static final float EDGE = 60;

    private static final String DEATH = "death";

    /** @param name a number, or `death` for the place where the player died last */
    record Place(String name, String dimension, double x, double y, double z) {}

    private final Toggle beam = has(new Toggle("beam", true));
    private final Toggle distance = has(new Toggle("distance", true));
    private final Toggle death = has(new Toggle("death", true));
    private final Level size = has(Level.percent("size"));
    private final Tint tint = has(new Tint(0));
    private final Label example = new Label(Type.TITLE);
    private Map<String, List<Place>> all = new TreeMap<>();
    private boolean read;
    private boolean dead;

    public Waypoints() {
        super("waypoints", Icon.WAYPOINT, Category.INFO);
    }

    @Override
    public Component about() {
        return Component.translatable("veyra.module.waypoints.about", VeyraClient.WAYPOINT.getTranslatedKeyMessage());
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("veyra").resolve("waypoints.json");
    }

    private static String world(Minecraft client) {
        ServerData server = client.getCurrentServer();
        if (server != null) {
            return server.ip;
        }
        var own = client.getSingleplayerServer();
        return own == null
                ? ""
                : "/"
                        + own.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                                .normalize()
                                .getFileName();
    }

    private List<Place> here(Minecraft client) {
        if (!read) {
            read = true;
            try {
                if (Files.exists(file())) {
                    Map<String, List<Place>> saved = GSON.fromJson(
                            Files.readString(file()), new TypeToken<Map<String, List<Place>>>() {}.getType());
                    if (saved != null) {
                        all = new TreeMap<>(saved);
                    }
                }
            } catch (IOException | JsonParseException err) {
                VeyraClient.LOG.warn("The waypoints could not be read", err);
            }
        }
        return all.computeIfAbsent(world(client), id -> new ArrayList<>());
    }

    private void save() {
        try {
            all.values().removeIf(List::isEmpty);
            Files.createDirectories(file().getParent());
            Path next = file().resolveSibling("waypoints.new");
            Files.writeString(next, GSON.toJson(all));
            Files.move(next, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException err) {
            VeyraClient.LOG.warn("The waypoints could not be saved", err);
        }
    }

    private static String dimension(LocalPlayer player) {
        return player.level().dimension().identifier().toString();
    }

    private static Component title(Place place) {
        return DEATH.equals(place.name)
                ? Component.translatable("veyra.waypoint.death")
                : Component.translatable("veyra.waypoint.name", place.name);
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        while (VeyraClient.WAYPOINT.consumeClick()) {
            press(client, player);
        }
        boolean now = player.isDeadOrDying();
        if (now && !dead && death.on()) {
            List<Place> places = here(client);
            places.removeIf(place -> DEATH.equals(place.name));
            places.add(new Place(DEATH, dimension(player), player.getX(), player.getY(), player.getZ()));
            save();
        }
        dead = now;
    }

    private void press(Minecraft client, LocalPlayer player) {
        List<Place> places = here(client);
        String dimension = dimension(player);
        Place near = null;
        for (Place place : places) {
            if (place.dimension.equals(dimension) && player.distanceToSqr(place.x, place.y, place.z) < NEAR * NEAR) {
                near = place;
            }
        }
        String said;
        if (near != null) {
            places.remove(near);
            said = "veyra.waypoint.gone";
        } else if (places.size() >= MOST) {
            client.gui.hud.setOverlayMessage(Component.translatable("veyra.waypoint.full"), false);
            return;
        } else {
            int number = 1;
            while (taken(places, Integer.toString(number))) {
                number++;
            }
            near = new Place(Integer.toString(number), dimension, player.getX(), player.getY(), player.getZ());
            places.add(near);
            said = "veyra.waypoint.saved";
        }
        client.gui.hud.setOverlayMessage(Component.translatable(said, title(near)), false);
        save();
    }

    private static boolean taken(List<Place> places, String name) {
        return places.stream().anyMatch(place -> place.name.equals(name));
    }

    private int color(int which) {
        return tint.at(Mth.frac(which * 0.382F));
    }

    @Override
    void draw(Glow glow, View view) {
        if (!beam.on()) {
            return;
        }
        String dimension = dimension(view.player());
        int which = 0;
        for (Place place : here(view.client())) {
            int color = color(which++);
            if (!place.dimension.equals(dimension)) {
                continue;
            }
            float x = view.x(place.x);
            float y = view.y(place.y);
            float z = view.z(place.z);
            float away = (float) Math.sqrt(x * x + z * z);
            float part = away > EDGE ? EDGE / away : 1;
            // It gets out of the way of who stands on it.
            float clear = Math.clamp((away - 1.5F) / 5, 0, 1);
            float wide = (0.35F + away * 0.006F) * part * size.part();
            view.standing(
                    glow, Glow.Shape.BEAM, x * part, y * part, z * part, wide, 90 * part, 0, Glow.fade(color, clear));
            glow.ground(
                    Glow.Shape.RING,
                    x * part,
                    (y + 0.05F) * part,
                    z * part,
                    0.8F * part,
                    0,
                    Glow.fade(color, 0.4F + 0.6F * clear));
        }
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector to, CameraRenderState camera, View view) {
        String dimension = dimension(view.player());
        int which = 0;
        for (Place place : here(view.client())) {
            int color = color(which++);
            if (!place.dimension.equals(dimension)) {
                continue;
            }
            float x = view.x(place.x);
            float y = view.y(place.y) + 2.2F;
            float z = view.z(place.z);
            float away = (float) Math.sqrt(x * x + y * y + z * z);
            if (away < 2.5F) {
                continue;
            }
            float part = away > EDGE ? EDGE / away : 1;
            float big = Math.max(1, away * part / 5) * size.part();
            Component text = title(place).copy().withColor(color & 0xFFFFFF);
            if (distance.on()) {
                text = text.copy()
                        .append(Component.literal("  " + Math.round(away) + " m")
                                .withColor(0xE6EAF0));
            }
            pose.pushPose();
            pose.translate(x * part, y * part, z * part);
            pose.scale(big, big, big);
            to.submitNameTag(pose, Vec3.ZERO, 0, text, true, LightCoordsUtil.pack(15, 15), camera);
            pose.popPose();
        }
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        for (int i = 0; i < 2; i++) {
            float middle = x + width * (i == 0 ? 0.32F : 0.74F);
            float ground = y + height * (i == 0 ? 0.88F : 0.70F);
            float wide = canvas.px(i == 0 ? 16 : 9) * size.part();
            int color = color(i);
            if (beam.on()) {
                Glow.show(canvas, Glow.Shape.BEAM, middle - wide, y, 2 * wide, ground - y, 0, color, color);
                Glow.show(
                        canvas,
                        Glow.Shape.RING,
                        middle - 2 * wide,
                        ground - 0.7F * wide,
                        4 * wide,
                        1.4F * wide,
                        0,
                        color,
                        color);
            }
            example.set(title(new Place(Integer.toString(i + 1), "", 0, 0, 0)).getString()
                    + (distance.on() ? i == 0 ? "  12 m" : "  240 m" : ""));
            int text = example.width(canvas.unit());
            int top = Math.round(ground) - canvas.px(i == 0 ? 74 : 56);
            canvas.round(
                    (int) middle - text / 2 - canvas.px(7), top, text + canvas.px(14), canvas.px(24), 6, 0xB0101418);
            canvas.text(example, (int) middle - text / 2, top + canvas.px(12), Colors.mix(color, 0xFFFFFFFF, 0.3F));
        }
    }
}
