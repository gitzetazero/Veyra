// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import dev.veyra.core.link.Worn;
import dev.veyra.core.menu.Person;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;

/** What the player has chosen for their own body. Nobody else sees it, and nobody else's body changes. */
public final class Own {
    private Own() {}

    public static boolean is(HumanoidRenderState state) {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && state instanceof AvatarRenderState avatar && avatar.id == client.player.getId();
    }

    /** Before the game draws a body with what it has found out about it. */
    public static void dress(Avatar entity, AvatarRenderState state) {
        if (entity != Minecraft.getInstance().player) {
            if (Modules.LOOKS.on() && Modules.LOOKS.nobodysArmor()) {
                bare(state);
            }
            return;
        }
        Worn.dress(state);
        if (shows(Modules.LOOKS, state)) {
            Modules.LOOKS.dress(state);
        }
        if (Modules.EMOTES.acts() || Person.shows(state) == Modules.EMOTES) {
            // Nothing in the hands while they dance.
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
            state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
            state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        }
        if (shows(Modules.CAPE, state)) {
            Modules.CAPE.dress(state);
        }
    }

    /** Whether a module changes a body: when it is on, or when the body is there to show it. */
    public static boolean shows(Module module, HumanoidRenderState state) {
        return module.on() || Person.shows(state) == module;
    }

    public static void bare(AvatarRenderState state) {
        state.headEquipment = ItemStack.EMPTY;
        state.chestEquipment = ItemStack.EMPTY;
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
    }

    public static boolean headless(AvatarRenderState state) {
        return Modules.LOOKS.headless() && is(state) && shows(Modules.LOOKS, state);
    }

    /** After the game has put every part of a body where it goes. */
    public static void move(HumanoidModel<?> model, HumanoidRenderState state) {
        boolean walks = shows(Modules.GAIT, state);
        boolean acts = Modules.EMOTES.acts() || Person.shows(state) == Modules.EMOTES;
        if (!walks && !acts || !is(state) || state.isPassenger || state.isFallFlying || state.swimAmount > 0) {
            return;
        }
        if (state.pose != Pose.STANDING && state.pose != Pose.CROUCHING) {
            return;
        }
        if (walks) {
            Modules.GAIT.move(model, state, Person.shows(state) == Modules.GAIT);
        }
        if (acts) {
            Modules.EMOTES.move(model, Person.shows(state) == Modules.EMOTES);
        }
    }
}
