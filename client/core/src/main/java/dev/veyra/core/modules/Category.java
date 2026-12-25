// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Icon;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What modules are for. */
public enum Category {
    WORLD(Icon.SKY, true),
    BODY(Icon.WINGS, true),
    HITS(Icon.HITS, true),
    HANDS(Icon.HAND, true),
    SCREEN(Icon.GRADE, true),
    COMBAT(Icon.COMBAT, false),
    INFO(Icon.INFO, false),
    CAMERA(Icon.CAMERA, false),
    /** Sounds, the chat and the menus. */
    GAME(Icon.TALK_SMALL, false),
    /** Only there while the player is in that server. */
    HYPIXEL(Icon.HYPIXEL, false);

    private final Icon icon;
    private final boolean visual;

    Category(Icon icon, boolean visual) {
        this.icon = icon;
        this.visual = visual;
    }

    public Icon icon() {
        return icon;
    }

    /** Whether it is part of what makes the game look better. */
    public boolean visual() {
        return visual;
    }

    public Component title() {
        return Component.translatable("veyra.category." + name().toLowerCase(Locale.ROOT));
    }
}
