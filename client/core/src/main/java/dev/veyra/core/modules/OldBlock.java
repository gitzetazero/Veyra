// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.modules;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Live;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;

/** The sword goes across as in 1.8 while the button to use is held. It is only how it looks. */
public final class OldBlock extends Live {
    private final Choice style = has(new Choice("block", "classic", "high", "push"));
    private final Toggle shield = has(new Toggle("no_shield", true));

    OldBlock() {
        super("old_block", Icon.OLD_BLOCK, Category.HANDS);
    }

    public boolean blocks() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        return on()
                && player != null
                && client.gui.screen() == null
                && client.options.keyUse.isDown()
                && player.getMainHandItem().is(ItemTags.SWORDS);
    }

    public boolean hidesShield() {
        return shield.on() && blocks();
    }

    /** `gone` goes from 0 to 1 over a swing. */
    public void move(PoseStack pose, float gone, int way) {
        float quick = (float) Math.sin(Math.sqrt(gone) * Math.PI);
        switch (style.index()) {
            case 0 -> {
                pose.rotateDegrees(Axis.YP, way * quick * -12);
                pose.rotateDegrees(Axis.XP, quick * -34);
            }
            case 1 -> {
                pose.translate(0, 0.12F, 0);
                pose.rotateDegrees(Axis.ZP, way * quick * 22);
                pose.rotateDegrees(Axis.XP, quick * -20);
            }
            default -> pose.translate(way * -0.06F * quick, 0.04F * quick, -0.34F * quick);
        }
        pose.translate(way * -0.14142136F, 0.08F, 0.14142136F);
        pose.rotateDegrees(Axis.XP, -102.25F);
        pose.rotateDegrees(Axis.YP, way * 13.365F);
        pose.rotateDegrees(Axis.ZP, way * 78.05F);
    }
}
