// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Icon;
import net.minecraft.network.chat.Component;

/** Something that the player can turn on. While it is off it does nothing at all. */
public class Module {
    private final String id;
    private final Icon icon;
    private boolean on;

    Module(String id, Icon icon) {
        this.id = id;
        this.icon = icon;
    }

    public final String id() {
        return id;
    }

    public final Icon icon() {
        return icon;
    }

    public final Component name() {
        return Component.translatable("veyra.module." + id);
    }

    public Component about() {
        return Component.translatable("veyra.module." + id + ".about");
    }

    public final boolean on() {
        return on;
    }

    final void turn(boolean next) {
        on = next;
    }
}
