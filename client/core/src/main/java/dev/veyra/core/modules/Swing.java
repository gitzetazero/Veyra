// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Live;
import net.minecraft.util.Mth;

/** How the hand moves when it hits. */
public final class Swing extends Live {
    private final Choice style = has(new Choice("swing", "soft", "slide", "spin", "stab", "chop", "flick"));
    private final Level strength = has(Level.percent("strength"));

    Swing() {
        super("swing", Icon.SWING, Category.HANDS);
    }

    /** `gone` goes from 0 to 1 over the swing and `way` is 1 for the right hand and -1 for the left one. */
    public void move(PoseStack pose, float gone, int way) {
        if (gone <= 0) {
            return;
        }
        float much = strength.part();
        float quick = Mth.sin(Mth.sqrt(gone) * Mth.PI) * much;
        float even = Mth.sin(gone * Mth.PI) * much;
        switch (style.index()) {
            case 0 -> {
                pose.translate(way * -0.24F * quick, 0.26F * quick, -0.10F * quick);
                pose.rotateDegrees(Axis.ZP, way * quick * 24);
                pose.rotateDegrees(Axis.XP, quick * -42);
            }
            case 1 -> {
                pose.translate(way * -0.50F * quick, 0.52F * quick, -0.22F * quick);
                pose.rotateDegrees(Axis.ZP, way * quick * 84);
                pose.rotateDegrees(Axis.YP, way * quick * 26);
                pose.rotateDegrees(Axis.XP, quick * -16);
            }
            case 2 -> {
                float ease = gone * gone * (3 - 2 * gone);
                pose.translate(way * -0.14F * even, 0.34F * even, -0.22F * even);
                pose.rotateDegrees(Axis.XP, -360 * ease);
            }
            case 3 -> {
                pose.translate(way * -0.26F * quick, 0.26F * quick, -0.62F * quick);
                pose.rotateDegrees(Axis.XP, -62 * Math.min(1, quick));
            }
            case 4 -> {
                pose.translate(
                        way * -0.26F * quick,
                        (0.30F * quick + 0.26F * Mth.sin(gone * Mth.TWO_PI) * much),
                        -0.20F * even);
                pose.rotateDegrees(Axis.XP, 24 * Mth.sin(gone * Mth.TWO_PI) * much - 62 * quick);
            }
            default -> {
                pose.translate(way * -0.10F * quick, 0.44F * quick, -0.10F * quick);
                pose.rotateDegrees(Axis.ZP, way * 58 * quick);
                pose.rotateDegrees(Axis.XP, -18 * even);
            }
        }
    }
}
