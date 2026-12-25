// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.renderer.fog.FogData;

/** Soft fog of any colour that starts where the player wants. */
public final class Mist extends Live {
    private final Tint tint = has(new Tint(1));
    private final Level start = has(new Level("start", 12, 0, 120, 4, " m"));
    private final Level end = has(new Level("end", 80, 16, 256, 8, " m"));
    private final Level light = has(new Level("light", 60, 10, 100, 5, " %"));

    public Mist() {
        super("mist", Icon.MIST, Category.WORLD);
    }

    public void fog(FogData fog) {
        int color = Colors.mix(0xFF000000, tint.at(0.35F), light.part());
        fog.color.set(Lens.red(color), Lens.green(color), Lens.blue(color), fog.color.w);
        // Never further than what the game lets see.
        fog.environmentalEnd = Math.min(fog.environmentalEnd, Math.max(start.value() + 8, end.value()));
        fog.environmentalStart = Math.min(start.value(), fog.environmentalEnd - 4);
    }
}
