// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Icon;
import java.util.List;
import net.minecraft.world.item.Items;

/** What decides a fight and runs out. */
final class Supplies extends Counts {
    Supplies() {
        super(
                "supplies",
                Icon.SUPPLIES,
                Category.COMBAT,
                new Place(true, true, 16, 92),
                List.of(Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.END_CRYSTAL, Items.ARROW));
    }
}
