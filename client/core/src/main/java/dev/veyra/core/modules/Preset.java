// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.google.gson.JsonElement;
import dev.veyra.core.option.Tint;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * @param modules the ones that it turns on, with what it chooses for each. Whatever it does not say is as it is at first
 */
public record Preset(String id, Map<Module, Map<String, JsonElement>> modules) {
    /** The colours that it has the most of, or the first ones of all. */
    public Tint tint() {
        Tint tint = new Tint(0);
        modules.forEach((module, chosen) -> {
            JsonElement color = chosen.get(tint.id());
            if (color != null && !tint.save().equals(color) && tint.index() == 0) {
                tint.load(color);
            }
        });
        return tint;
    }

    public Component name() {
        return Component.translatable("veyra.preset." + id);
    }

    public Component about() {
        return Component.translatable("veyra.preset." + id + ".about");
    }
}
