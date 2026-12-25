// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.link;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.body.Looks;
import dev.veyra.core.visual.Paint;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jspecify.annotations.Nullable;

/** The skin and the capes of the account. The launcher changes them, for everyone who sees the player. */
public final class Worn {
    /** `player` is whose skin it is, if it has been looked for. `front` is a picture of 16 × 32. */
    public record Look(
            String id,
            String player,
            @Nullable Identifier front,
            @Nullable PlayerSkin skin) {}

    public record Cape(String id, String name, @Nullable Identifier picture, boolean worn) {}

    public record All(@Nullable Look skin, List<Cape> capes, List<Look> kept) {}

    /** What the player has put on since the game started: the game itself finds it out much later. */
    private static @Nullable PlayerSkin own;

    private Worn() {}

    static void forget() {
        own = null;
    }

    /** What the player wears, when it is not what the game believes. */
    public static PlayerSkin of(PlayerSkin known) {
        return own == null ? known : own;
    }

    public static void dress(AvatarRenderState state) {
        if (own != null) {
            state.skin = own;
        }
    }

    /** Gets an answer: what there is, or why not. */
    public interface Answer {
        void take(@Nullable All all, String problem);
    }

    public static void open(Answer then) {
        ask(Link.of("wardrobe"), false, then);
    }

    /** `kind` is `player`, with a name, or `kept`, with the id of one of its skins. */
    public static void wear(Look look, Answer then) {
        JsonObject change = Link.of(look.player.isEmpty() ? "kept" : "player");
        change.addProperty(look.player.isEmpty() ? "id" : "name", look.player.isEmpty() ? look.id : look.player);
        change(change, then);
    }

    /** Without an id, no cape at all. */
    public static void wearCape(@Nullable String id, Answer then) {
        JsonObject change = Link.of("cape");
        change.addProperty("id", id);
        change(change, then);
    }

    private static void change(JsonObject change, Answer then) {
        JsonObject ask = Link.of("wear");
        ask.add("change", change);
        ask(ask, true, then);
    }

    private static void ask(JsonObject ask, boolean changes, Answer then) {
        Link.ask(ask, answer -> {
            All all = answer.has("wardrobe") ? all(answer.getAsJsonObject("wardrobe")) : null;
            if (all != null && changes) {
                put(answer.getAsJsonObject("wardrobe"));
            }
            then.take(all, Link.text(answer, "problem"));
        });
    }

    public static void find(String name, Consumer<@Nullable Look> found, Consumer<String> problem) {
        JsonObject ask = Link.of("findSkin");
        ask.addProperty("name", name);
        Link.ask(ask, answer -> {
            if (answer.has("look")) {
                found.accept(look(answer.getAsJsonObject("look"), "found"));
            } else {
                problem.accept(Link.text(answer, "problem"));
            }
        });
    }

    private static All all(JsonObject from) {
        JsonElement skin = from.get("skin");
        List<Look> kept = each(from, "kept")
                .map(one -> look(one, "kept/" + Images.name(Link.text(one, "id"))))
                .toList();
        List<Cape> capes = each(from, "capes")
                .map(one -> {
                    String id = Link.text(one, "id");
                    Identifier picture = Images.put("cape/" + Images.name(id), Link.text(one, "picture"));
                    return new Cape(
                            id, Link.text(one, "name"), picture, one.get("worn").getAsBoolean());
                })
                .toList();
        return new All(skin == null || skin.isJsonNull() ? null : look(skin.getAsJsonObject(), "mine"), capes, kept);
    }

    private static java.util.stream.Stream<JsonObject> each(JsonObject from, String name) {
        return StreamSupport.stream(from.getAsJsonArray(name).spliterator(), false)
                .map(JsonElement::getAsJsonObject);
    }

    private static Look look(JsonObject from, String name) {
        Identifier front = Images.put(name + "/front", Link.text(from, "front"));
        return new Look(Link.text(from, "id"), Link.text(from, "player"), front, skin(from, name + "/skin", null));
    }

    private static @Nullable PlayerSkin skin(JsonObject from, String name, ClientAsset.@Nullable Texture cape) {
        NativeImage image = Images.read(Link.text(from, "image"));
        if (image == null) {
            return null;
        }
        PlayerModelType model = from.get("slim").getAsBoolean() ? PlayerModelType.SLIM : PlayerModelType.WIDE;
        Identifier id = Paint.put("link/" + name, Looks.modern(image));
        return new PlayerSkin(new ClientAsset.ResourceTexture(id, id), cape, null, model, true);
    }

    /** From now on the player is seen like this, here and in the first screen. */
    private static void put(JsonObject from) {
        JsonElement skin = from.get("skin");
        if (skin == null || skin.isJsonNull()) {
            return;
        }
        ClientAsset.Texture cape = each(from, "capes")
                .filter(one -> one.get("worn").getAsBoolean())
                .findFirst()
                .map(one -> Images.put("worn/cape", Link.text(one, "image")))
                .map(id -> new ClientAsset.ResourceTexture(id, id))
                .orElse(null);
        own = skin(skin.getAsJsonObject(), "worn/skin", cape);
    }
}
