// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Something larger when what the player was hitting falls. */
public final class Kills extends Visual {
    private static final Glow.Shape[] SHAPES = {Glow.Shape.BEAM, Glow.Shape.BLOOM, Glow.Shape.SEAL};
    /** Ticks after a hit in which falling is because of it. */
    private static final int SOON = 100;

    private final Choice shape = has(new Choice("kill", "beam", "flower", "seal"));
    private final Tint tint = has(new Tint(0));
    private final Level size = has(Level.percent("size"));
    private final Marks marks = new Marks();
    private final Sparks sparks = new Sparks(Glow.Shape.DISC, -0.7F);
    private final Sparks streaks = new Sparks(Glow.Shape.STREAK, -3);
    private @Nullable LivingEntity last;
    private int left;

    public Kills() {
        super("kills", Icon.KILLS, Category.HITS);
    }

    void hit(LivingEntity entity) {
        last = entity;
        left = SOON;
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float moment = Mth.frac(Visuals.now() * 0.55F);
        float grown = 1 - (1 - moment) * (1 - moment);
        float wide = width * 0.42F * Math.min(1.2F, size.part()) * grown;
        float middle = x + width / 2F;
        float clear = Math.min(1, 3 * (1 - moment));
        if (shape.index() == 0) {
            float half = canvas.px(30) * size.part();
            Glow.show(
                    canvas,
                    Glow.Shape.BEAM,
                    middle - half,
                    y,
                    2 * half,
                    height * 0.8F,
                    moment,
                    Glow.fade(tint.at(0), clear),
                    Glow.fade(tint.at(1), clear));
        }
        float ground = y + height * (shape.index() == 0 ? 0.8F : 0.55F);
        Glow.show(
                canvas,
                shape.index() == 0 ? Glow.Shape.RING : SHAPES[shape.index()],
                middle - wide,
                ground - wide * 0.36F,
                2 * wide,
                2 * wide * 0.36F,
                moment,
                Glow.fade(tint.at(0), clear),
                Glow.fade(tint.at(1), clear));
        for (int i = 0; i < 12; i++) {
            float turn = i * 2.4F;
            float far = grown * canvas.px(30 + 12 * (i % 4));
            float big = canvas.px(5 + i % 3 * 2);
            int color = Glow.fade(tint.at(i / 11F), 1 - moment);
            Glow.show(
                    canvas,
                    Glow.Shape.DISC,
                    middle + Mth.cos(turn) * far - big,
                    ground - moment * canvas.px(50 + 8 * (i % 5)) - big,
                    2 * big,
                    2 * big,
                    0,
                    color,
                    color);
        }
    }

    @Override
    void forget() {
        last = null;
        marks.clear();
        sparks.clear();
        streaks.clear();
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        if (last == null) {
            return;
        }
        if (last.isDeadOrDying()) {
            fall(last);
            last = null;
        } else if (--left <= 0 || last.isRemoved()) {
            last = null;
        }
    }

    private void fall(LivingEntity entity) {
        float big = (1.1F + entity.getBbWidth()) * size.part();
        marks.add(
                SHAPES[shape.index()],
                entity.getX(),
                entity.getY() + 0.03,
                entity.getZ(),
                Visuals.now(),
                1.25F,
                big,
                tint.at(0.1F));
        for (int i = 0; i < 16; i++) {
            double angle = Math.random() * Math.PI * 2;
            double out = entity.getBbWidth() * (0.4 + 0.7 * Math.random());
            streaks.add(
                    entity.getX() + Math.cos(angle) * out,
                    entity.getY() + 0.3 * Math.random(),
                    entity.getZ() + Math.sin(angle) * out,
                    (float) Math.cos(angle) * 0.4F,
                    7 * Sparks.some(),
                    (float) Math.sin(angle) * 0.4F,
                    1.1F * Sparks.some(),
                    0.05F,
                    tint.at((float) Math.random()));
        }
        for (int i = 0; i < 46; i++) {
            double angle = Math.random() * Math.PI * 2;
            double out = Math.random() * entity.getBbWidth() * 0.7;
            sparks.add(
                    entity.getX() + Math.cos(angle) * out,
                    entity.getY() + Math.random() * entity.getBbHeight(),
                    entity.getZ() + Math.sin(angle) * out,
                    (float) Math.cos(angle) * 0.7F,
                    1.2F * Sparks.some(),
                    (float) Math.sin(angle) * 0.7F,
                    1.7F * Sparks.some(),
                    0.10F * Sparks.some(),
                    tint.at((float) Math.random()));
        }
    }

    @Override
    void draw(Glow glow, View view) {
        marks.draw(glow, view);
        sparks.draw(glow, view);
        streaks.draw(glow, view);
    }
}
