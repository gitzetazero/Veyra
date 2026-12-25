// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.renderer.state.LightmapRenderState;

/** Light where there is none. */
public final class Bright extends Live {
    private final Level strength = has(new Level("strength", 100, 10, 100, 5, " %"));

    public Bright() {
        super("bright", Icon.BRIGHT, Category.WORLD);
    }

    public void light(LightmapRenderState state) {
        state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, strength.part());
    }
}
