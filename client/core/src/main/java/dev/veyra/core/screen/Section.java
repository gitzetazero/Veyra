// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.screen;

import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Hypixel;
import dev.veyra.core.modules.Module;
import dev.veyra.core.ui.Icon;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;

/**
 * One of the places of the menu.
 *
 * @param inner whether it is part of the one above
 * @param first whether there is a space before it
 */
record Section(Icon icon, Component title, Predicate<Module> has, boolean inner, boolean first) {
    private static final Icon PRESETS = Icon.PRESETS;
    private static final List<Section> ALL = all();
    private static final List<Section> USUAL = ALL.subList(0, ALL.size() - 1);

    /** The ones that are there now. */
    static List<Section> now() {
        return Hypixel.here() ? ALL : USUAL;
    }

    /** The one with whole looks, and not modules. */
    boolean presets() {
        return icon == PRESETS;
    }

    private static List<Section> all() {
        List<Section> all = new ArrayList<>();
        all.add(new Section(Icon.ALL, Component.translatable("veyra.section.all"), module -> true, false, false));
        all.add(new Section(PRESETS, Component.translatable("veyra.presets"), module -> false, false, false));
        all.add(new Section(Icon.STAR, Component.translatable("veyra.section.stars"), Module::star, false, false));
        all.add(new Section(
                Icon.VISUALS,
                Component.translatable("veyra.section.visuals"),
                module -> module.category().visual(),
                false,
                true));
        boolean first = true;
        for (Category category : Category.values()) {
            boolean visual = category.visual();
            all.add(new Section(
                    category.icon(),
                    category.title(),
                    module -> module.category() == category,
                    visual,
                    !visual && first));
            first &= visual;
        }
        return List.copyOf(all);
    }
}
