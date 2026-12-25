// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.option;

import com.google.gson.JsonElement;
import net.minecraft.network.chat.Component;

/** Something about a module that the player can choose. */
public abstract sealed class Option permits Level, Choice, Toggle, Tint, Picture {
    private final String id;

    Option(String id) {
        this.id = id;
    }

    public final String id() {
        return id;
    }

    public final Component name() {
        return Component.translatable("veyra.option." + id);
    }

    /** Goes back to what it was the first time. */
    public abstract void reset();

    public abstract JsonElement save();

    /** Takes what was saved, if it still makes sense. */
    public abstract void load(JsonElement saved);
}
