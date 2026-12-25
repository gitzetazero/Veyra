// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.option;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class Toggle extends Option {
    private final boolean first;
    private boolean on;

    public Toggle(String id, boolean first) {
        super(id);
        this.first = first;
        on = first;
    }

    public boolean on() {
        return on;
    }

    public void turn() {
        on = !on;
    }

    @Override
    public void reset() {
        on = first;
    }

    @Override
    public JsonElement save() {
        return new JsonPrimitive(on);
    }

    @Override
    public void load(JsonElement saved) {
        if (saved.isJsonPrimitive() && saved.getAsJsonPrimitive().isBoolean()) {
            on = saved.getAsBoolean();
        }
    }
}
