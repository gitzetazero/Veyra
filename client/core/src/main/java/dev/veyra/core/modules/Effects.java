// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.ui.Label;
import dev.veyra.core.ui.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;

/** The potions at work and the time left of each. */
final class Effects extends HudModule {
    private static final int GAP = 12;
    private static final int TOP = 4;
    private static final int TICKS = 20;
    private static final List<MobEffectInstance> EXAMPLE = List.of(
            new MobEffectInstance(MobEffects.SPEED, 72 * TICKS, 1),
            new MobEffectInstance(MobEffects.NIGHT_VISION, 270 * TICKS));

    private static final class Row {
        final Label name = new Label(Type.DETAIL);
        final Label left = new Label(Type.DETAIL);
        boolean ending;
    }

    private final List<Row> rows = new ArrayList<>();
    private int count;
    private int nameWidth;

    Effects() {
        super("effects", Icon.EFFECTS, Category.INFO, new Place(true, false, 16, 16));
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        Collection<MobEffectInstance> active = player.getActiveEffects();
        if (active.isEmpty()) {
            count = 0;
            if (!Modules.moving()) {
                return;
            }
            active = EXAMPLE;
        }
        List<MobEffectInstance> list = active.stream()
                .filter(MobEffectInstance::showIcon)
                .sorted(Comparator.comparing(MobEffectInstance::getDescriptionId))
                .toList();
        count = list.size();
        while (rows.size() < count) {
            rows.add(new Row());
        }
        float rate = player.level().tickRateManager().tickrate();
        for (int i = 0; i < count; i++) {
            MobEffectInstance effect = list.get(i);
            Row row = rows.get(i);
            int level = effect.getAmplifier() + 1;
            String name = effect.getEffect().value().getDisplayName().getString();
            row.name.set(level > 1 && level <= 10 ? name + " " + I18n.get("enchantment.level." + level) : name);
            // The game's sign for no end is not in VEYRA's font.
            row.left.set(
                    effect.isInfiniteDuration()
                            ? "–"
                            : MobEffectUtil.formatDuration(effect, 1, rate).getString());
            row.ending = effect.endsWithin(10 * TICKS);
        }
    }

    @Override
    boolean shows() {
        return count > 0;
    }

    @Override
    void measure(Minecraft client, LocalPlayer player, Canvas canvas) {
        nameWidth = 0;
        int leftWidth = 0;
        for (int i = 0; i < count; i++) {
            nameWidth = Math.max(nameWidth, rows.get(i).name.width(canvas.unit()));
            leftWidth = Math.max(leftWidth, rows.get(i).left.width(canvas.unit()));
        }
        size(
                nameWidth + leftWidth + canvas.px(GAP) + 2 * canvas.px(SIDE_SPACE),
                count * canvas.px(LINE) + 2 * canvas.px(TOP));
    }

    @Override
    void draw(Canvas canvas, int left, int top) {
        chip(canvas);
        int right = left + width() - canvas.px(SIDE_SPACE);
        int middle = top + canvas.px(TOP) + canvas.px(LINE) / 2;
        for (int i = 0; i < count; i++) {
            Row row = rows.get(i);
            int name = row.name.width(canvas.unit());
            canvas.text(row.name, left + canvas.px(SIDE_SPACE) + nameWidth - name, middle, Colors.KNOB);
            int time = row.left.width(canvas.unit());
            canvas.text(row.left, right - time, middle, row.ending ? Colors.WARNING : Colors.TEXT);
            middle += canvas.px(LINE);
        }
    }
}
