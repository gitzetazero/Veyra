// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.option.Option;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Something that the player can turn on. While it is off it does nothing at all. */
public class Module {
    private final String id;
    private final Icon icon;
    private final Category category;
    private final List<Option> options = new ArrayList<>();
    private boolean on;
    private boolean star;

    protected Module(String id, Icon icon, Category category) {
        this.id = id;
        this.icon = icon;
        this.category = category;
    }

    /** Gives it something that the player can choose. */
    protected final <T extends Option> T has(T option) {
        options.add(option);
        return option;
    }

    public final String id() {
        return id;
    }

    public final Icon icon() {
        return icon;
    }

    public final Category category() {
        return category;
    }

    public final List<Option> options() {
        return Collections.unmodifiableList(options);
    }

    public final Component name() {
        return Component.translatable("veyra.module." + id);
    }

    /** The colours that the player has given it, if it has any. */
    public final @Nullable Tint tint() {
        for (Option option : options) {
            if (option instanceof Tint tint) {
                return tint;
            }
        }
        return null;
    }

    /** Shows how it looks now, for the menu. */
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        canvas.icon(icon, x + (width - canvas.px(22)) / 2, y + (height - canvas.px(22)) / 2, Colors.TEXT);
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

    /** Whether it is one of the player's favourites. */
    public final boolean star() {
        return star;
    }

    public final void star(boolean next) {
        star = next;
    }
}
