// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.veyra.core.ui.Colors;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** Two colours that go together, or any two that the player makes. */
public final class Tint extends Option {
    /** A pair of colours with a name. */
    public record Pair(String id, int from, int to) {}

    public static final List<Pair> PAIRS = List.of(
            new Pair("aurora", 0xFF5CF0B8, 0xFF4A6CFF),
            new Pair("ice", 0xFFB4F0FF, 0xFF3F8CFF),
            new Pair("violet", 0xFFC9A0FF, 0xFF6A45FF),
            new Pair("rose", 0xFFFF9ED0, 0xFFFF4D80),
            new Pair("ember", 0xFFFFC46B, 0xFFFF4A2E),
            new Pair("gold", 0xFFFFEBA6, 0xFFE8A11E),
            new Pair("lime", 0xFFD9FF80, 0xFF35C257),
            new Pair("blood", 0xFFFF6E6E, 0xFFB3122D),
            new Pair("white", 0xFFFFFFFF, 0xFF9FA8B4));
    /** Goes through every colour. */
    public static final int RAINBOW = PAIRS.size();
    /** The player's own. */
    public static final int OWN = RAINBOW + 1;

    public static final int COUNT = OWN + 1;
    private static final int LAP = 9000;

    private final int first;
    private int index;
    private float hue = 0.45F;

    public Tint(int first) {
        super("color");
        this.first = first;
        index = first;
    }

    public int index() {
        return index;
    }

    public void choose(int which) {
        index = Math.clamp(which, 0, COUNT - 1);
    }

    /** The player's own colour, from 0 to 1 around the wheel. */
    public float hue() {
        return hue;
    }

    public void hue(float next) {
        hue = Math.clamp(next, 0, 1);
    }

    /** The colour at a place between the two, from 0 to 1. */
    public int at(float place) {
        return at(index, place);
    }

    public int at(int which, float place) {
        if (which < PAIRS.size()) {
            Pair pair = PAIRS.get(which);
            return Colors.mix(pair.from, pair.to, Math.clamp(place, 0, 1));
        }
        if (which == OWN) {
            return wheel(hue + 0.09F * place, 0.62F + 0.25F * place);
        }
        return wheel((Util.getMillis() % LAP) / (float) LAP + 0.35F * place, 0.6F);
    }

    public static int wheel(float place, float strong) {
        return 0xFF000000 | Mth.hsvToRgb(Mth.positiveModulo(place, 1), strong, 1);
    }

    @Override
    public void reset() {
        index = first;
    }

    @Override
    public JsonElement save() {
        String pair = index < PAIRS.size() ? PAIRS.get(index).id : index == RAINBOW ? "rainbow" : "own";
        JsonObject saved = named(pair).getAsJsonObject();
        if (index == OWN) {
            saved.addProperty("hue", hue);
        }
        return saved;
    }

    /** One of the pairs that have a name, as it is saved. */
    public static JsonElement named(String pair) {
        JsonObject saved = new JsonObject();
        saved.addProperty("pair", pair);
        return saved;
    }

    @Override
    public void load(JsonElement saved) {
        if (!(saved instanceof JsonObject object) || !object.has("pair")) {
            return;
        }
        String pair = object.get("pair").getAsString();
        for (int i = 0; i < PAIRS.size(); i++) {
            if (PAIRS.get(i).id.equals(pair)) {
                index = i;
            }
        }
        if (pair.equals("rainbow")) {
            index = RAINBOW;
        } else if (pair.equals("own")) {
            index = OWN;
        }
        if (object.has("hue")) {
            hue(object.get("hue").getAsFloat());
        }
    }
}
