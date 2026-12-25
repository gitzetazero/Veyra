// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** A module that draws light in the world. */
abstract class Visual extends Module {
    Visual(String id, Icon icon, Category category) {
        super(id, icon, category);
    }

    /** Called on every tick of the game while it is on. */
    void tick(Minecraft client, LocalPlayer player) {}

    abstract void draw(Glow glow, View view);

    /** Another world, or the module goes off: what it was doing is over. */
    void forget() {}
}
