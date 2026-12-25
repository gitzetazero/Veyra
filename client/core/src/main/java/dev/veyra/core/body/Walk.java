// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import dev.veyra.core.visual.Visuals;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** Another way of walking, with knees and elbows. */
public final class Walk extends Module {
    private static final float TURN = 0.6662F;

    private final Choice style = has(new Choice("gait", "loose", "ninja", "swagger", "march", "hop", "sneak"));
    private final Level strength = has(Level.percent("strength"));
    private final Stance stance = new Stance();

    public Walk() {
        super("gait", Icon.GAIT, Category.BODY);
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        Person.live(canvas, x, y, width, height, 0.82F, 118, this);
    }

    /** The body in the picture of the menu always walks. */
    void move(HumanoidModel<?> model, HumanoidRenderState state, boolean pictured) {
        float step = pictured ? Visuals.now() * 7 : state.walkAnimationPos * TURN;
        float fast = pictured ? 0.85F : Math.min(1, state.walkAnimationSpeed);
        if (fast < 0.01F) {
            return;
        }
        stance.clear();
        Gait.values()[style.index()].pose(stance, step, Math.min(1.25F, fast * strength.part()));
        boolean free = free(state);
        // It goes in little by little, as the first steps are slow.
        stance.put(model, Math.min(1, fast * 4), free, true, 1, 1);
    }

    /** Whether the arms are doing nothing else. */
    private static boolean free(HumanoidRenderState state) {
        return !state.isUsingItem
                && state.currentSwing == null
                && plain(state.rightArmPose)
                && plain(state.leftArmPose);
    }

    private static boolean plain(HumanoidModel.ArmPose pose) {
        return pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM;
    }
}
