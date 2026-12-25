// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.modules.Category;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** The ground lights up when the player jumps. */
public final class Ripples extends Visual {
    private static final Glow.Shape[] SHAPES = {Glow.Shape.RIPPLE, Glow.Shape.SEAL, Glow.Shape.BLOOM};

    private final Choice shape = has(new Choice("ripple", "waves", "seal", "flower"));
    private final Tint tint = has(new Tint(0));
    private final Level size = has(Level.percent("size"));
    private final Toggle landing = has(new Toggle("landing", true));
    private final Marks marks = new Marks();
    private boolean grounded = true;
    private double ground;

    public Ripples() {
        super("ripples", Icon.RIPPLES, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        float moment = Mth.frac(Visuals.now() * 0.55F);
        float grown = 1 - (1 - moment) * (1 - moment);
        float wide = width * 0.42F * Math.min(1.2F, size.part()) * grown;
        float lean = 0.42F;
        Glow.show(
                canvas,
                SHAPES[shape.index()],
                x + width / 2F - wide,
                y + height * 0.55F - wide * lean,
                2 * wide,
                2 * wide * lean,
                moment,
                Glow.fade(tint.at(0), 2 * (1 - moment)),
                Glow.fade(tint.at(1), 2 * (1 - moment)));
    }

    @Override
    void forget() {
        marks.clear();
        grounded = true;
    }

    @Override
    void tick(Minecraft client, LocalPlayer player) {
        boolean now = player.onGround();
        boolean jumps = grounded && !now && player.getDeltaMovement().y > 0;
        boolean lands = !grounded && now && landing.on();
        if ((jumps || lands) && !player.isInWater()) {
            marks.add(
                    SHAPES[shape.index()],
                    player.getX(),
                    (jumps ? ground : player.getY()) + 0.02,
                    player.getZ(),
                    Visuals.now(),
                    lands ? 0.75F : 1.1F,
                    (lands ? 0.9F : 1.45F) * size.part(),
                    tint.at(lands ? 0.8F : 0.15F));
        }
        grounded = now;
        if (now) {
            ground = player.getY();
        }
    }

    @Override
    void draw(Glow glow, View view) {
        marks.draw(glow, view);
    }
}
