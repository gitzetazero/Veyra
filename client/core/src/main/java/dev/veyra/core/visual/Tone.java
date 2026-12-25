// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** The colour of the light: one for the sky and another for torches and lamps. */
public final class Tone extends Live {
    private final Tint tint = has(new Tint(2));
    private final Level strength = has(new Level("strength", 50, 5, 100, 5, " %"));

    public Tone() {
        super("tone", Icon.TONE, Category.WORLD);
    }

    public void light(LightmapRenderState state) {
        state.skyLightColor = colored(state.skyLightColor, tint.at(0));
        state.ambientColor = colored(state.ambientColor, tint.at(0));
        state.blockLightTint = colored(state.blockLightTint, tint.at(1));
        state.nightVisionColor = colored(state.nightVisionColor, tint.at(0));
    }

    private Vector3fc colored(Vector3fc light, int color) {
        float much = strength.part();
        return new Vector3f(
                light.x() * (1 - much + much * Lens.red(color)),
                light.y() * (1 - much + much * Lens.green(color)),
                light.z() * (1 - much + much * Lens.blue(color)));
    }
}
