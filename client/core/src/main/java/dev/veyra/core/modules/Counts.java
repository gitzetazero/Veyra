// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** How many of some things the player carries. */
abstract class Counts extends HudModule {
    private static final int ITEM = 24;
    private static final int GAP = 10;

    private static final class One {
        final Item item;
        /** Made when it is first drawn: the game is still not ready for it when the modules are. */
        ItemStack picture = ItemStack.EMPTY;

        final Label label = new Label(Type.TITLE);
        int count = -1;

        One(Item item) {
            this.item = item;
        }
    }

    private final List<One> all;
    private List<One> carried = List.of();

    Counts(String id, Icon icon, Category category, Place first, List<Item> items) {
        super(id, icon, category, first);
        all = items.stream().map(One::new).toList();
    }

    @Override
    final void tick(Minecraft client, LocalPlayer player) {
        Inventory bag = player.getInventory();
        List<One> now = new ArrayList<>(all.size());
        for (One one : all) {
            int count = 0;
            for (int i = 0; i < bag.getContainerSize(); i++) {
                ItemStack stack = bag.getItem(i);
                if (stack.is(one.item)) {
                    count += stack.getCount();
                }
            }
            if (count != one.count) {
                one.count = count;
                one.label.set(Integer.toString(count));
            }
            if (count > 0 || Modules.moving()) {
                now.add(one);
            }
        }
        carried = now;
    }

    @Override
    final boolean shows() {
        return !carried.isEmpty();
    }

    @Override
    final void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        int wide = 2 * canvas.px(SIDE_SPACE) + (carried.size() - 1) * canvas.px(GAP);
        for (One one : carried) {
            wide += canvas.px(ITEM + 4) + one.label.width(canvas.unit());
        }
        size(wide, canvas.px(36));
    }

    @Override
    final void draw(Canvas canvas, int left, int top) {
        chip(canvas);
        int item = canvas.px(ITEM);
        int x = left + canvas.px(SIDE_SPACE);
        for (One one : carried) {
            if (one.picture.isEmpty()) {
                one.picture = new ItemStack(one.item);
            }
            canvas.item(one.picture, x, top + (height() - item) / 2, item);
            x += item + canvas.px(4);
            canvas.text(one.label, x, top + height() / 2, one.count == 0 ? Colors.FAINT : Colors.TEXT);
            x += one.label.width(canvas.unit()) + canvas.px(GAP);
        }
    }
}
