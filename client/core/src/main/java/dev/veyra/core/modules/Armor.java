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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The armour that the player wears and the uses left in each piece. */
final class Armor extends HudModule {
    private static final int ITEM = 32;
    private static final int GAP = 12;
    private static final int TOP = 6;
    private static final int HEIGHT = 66;
    /** Below this part of its uses, a piece is about to break. */
    private static final float FEW = 0.15F;

    private static final List<EquipmentSlot> SLOTS =
            List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private static final class Piece {
        ItemStack stack = ItemStack.EMPTY;
        final Label left = new Label(Type.DETAIL);
        boolean few;
    }

    private final List<Piece> pieces = SLOTS.stream().map(slot -> new Piece()).toList();
    private List<Piece> worn = List.of();

    Armor() {
        super("armor", Icon.ARMOR, Category.COMBAT, new Place(true, true, 16, 16));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        boolean example = Modules.moving()
                && SLOTS.stream().allMatch(slot -> player.getItemBySlot(slot).isEmpty());
        List<Piece> now = new ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            piece.stack = example ? example(i) : player.getItemBySlot(SLOTS.get(i));
            if (piece.stack.isEmpty()) {
                continue;
            }
            now.add(piece);
            int most = piece.stack.getMaxDamage();
            int left = most - piece.stack.getDamageValue();
            piece.left.set(most > 0 ? Integer.toString(left) : "");
            piece.few = most > 0 && left < most * FEW;
        }
        worn = now;
    }

    private static ItemStack example(int slot) {
        return new ItemStack(
                switch (slot) {
                    case 0 -> Items.DIAMOND_HELMET;
                    case 1 -> Items.DIAMOND_CHESTPLATE;
                    case 2 -> Items.DIAMOND_LEGGINGS;
                    default -> Items.DIAMOND_BOOTS;
                });
    }

    @Override
    boolean shows() {
        return !worn.isEmpty();
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        int width = worn.size() * canvas.px(ITEM) + (worn.size() - 1) * canvas.px(GAP);
        size(width + 2 * canvas.px(GAP), canvas.px(HEIGHT));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        chip(canvas);
        int item = canvas.px(ITEM);
        int x = left + canvas.px(GAP);
        for (Piece piece : worn) {
            canvas.item(piece.stack, x, top + canvas.px(TOP), item);
            canvas.text(
                    piece.left,
                    x + (item - piece.left.width(canvas.unit())) / 2,
                    top + canvas.px(50),
                    piece.few ? Colors.WARNING : Colors.TEXT);
            x += item + canvas.px(GAP);
        }
    }
}
