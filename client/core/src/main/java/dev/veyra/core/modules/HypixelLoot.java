// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Icon;
import java.util.List;
import net.minecraft.world.item.Items;

/** What things cost in Bed Wars. */
final class HypixelLoot extends Counts {
    HypixelLoot() {
        super(
                "hypixel_loot",
                Icon.RESOURCES,
                Category.HYPIXEL,
                new Place(true, false, 16, 238),
                List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.EMERALD));
    }
}
