// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.player.LocalPlayer;

/** A piece of the night sky behind a weapon while it swings. */
public final class Blade extends HandGlow {
    private final Level length = has(Level.percent("length"));

    public Blade() {
        super("blade", Icon.BLADE);
        colors(2);
    }

    float length() {
        return 0.42F * length.part();
    }

    boolean swings(LocalPlayer player) {
        return player.isSwinging() && !player.getMainHandItem().isEmpty();
    }
}
