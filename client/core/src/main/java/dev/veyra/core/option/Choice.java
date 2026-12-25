// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import net.minecraft.network.chat.Component;

/** One of a few ways of being. The first one is the usual. */
public final class Choice extends Option {
    private final List<String> all;
    private int index;

    public Choice(String id, String... all) {
        super(id);
        this.all = List.of(all);
    }

    public int index() {
        return index;
    }

    public int size() {
        return all.size();
    }

    public Component name(int which) {
        return Component.translatable("veyra.option." + id() + "." + all.get(which));
    }

    public void choose(int which) {
        index = Math.clamp(which, 0, all.size() - 1);
    }

    /** The one that shows what the player has brought, if there is one. */
    public void own() {
        int own = all.indexOf("own");
        if (own >= 0) {
            index = own;
        }
    }

    @Override
    public void reset() {
        index = 0;
    }

    @Override
    public JsonElement save() {
        return new JsonPrimitive(all.get(index));
    }

    @Override
    public void load(JsonElement saved) {
        if (saved.isJsonPrimitive()) {
            index = Math.max(0, all.indexOf(saved.getAsString()));
        }
    }
}
