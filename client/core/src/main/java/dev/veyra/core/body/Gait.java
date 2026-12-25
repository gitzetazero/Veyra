// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import net.minecraft.util.Mth;

/** The ways of walking. */
enum Gait {
    /** As the game's, with knees and elbows. */
    LOOSE {
        @Override
        void pose(Stance to, float step, float fast) {
            limbs(to, step, 0.85F * fast, 0.75F * fast);
            to.bend[Joints.RIGHT_LEG] = fast * 1.15F * lift(step);
            to.bend[Joints.LEFT_LEG] = fast * 1.15F * lift(step + Mth.PI);
            to.elbows(-0.22F - 0.55F * fast);
            to.pitch = 0.09F * fast;
            to.down = -0.7F * fast * Math.abs(Mth.sin(step));
            Stance.set(to.body, 0, 0.09F * fast * Mth.cos(step), 0);
        }
    },
    NINJA {
        @Override
        void pose(Stance to, float step, float fast) {
            limbs(to, step, 1.15F * fast, 0);
            to.bend[Joints.RIGHT_LEG] = fast * 1.7F * lift(step) + 0.15F * fast;
            to.bend[Joints.LEFT_LEG] = fast * 1.7F * lift(step + Mth.PI) + 0.15F * fast;
            to.arms(1.15F * fast, 0, 0.05F + 0.28F * fast);
            to.elbows(-0.08F);
            to.pitch = 0.42F * fast;
            Stance.set(to.head, -0.35F * fast, 0, 0);
            to.down = -0.5F * fast * Math.abs(Mth.sin(step));
        }
    },
    SWAGGER {
        @Override
        void pose(Stance to, float step, float fast) {
            limbs(to, step, 0.62F * fast, 0.62F * fast);
            to.rightArm[Stance.Z] = 0.10F + 0.26F * fast;
            to.leftArm[Stance.Z] = -0.10F - 0.26F * fast;
            to.bend[Joints.RIGHT_LEG] = fast * 0.6F * lift(step);
            to.bend[Joints.LEFT_LEG] = fast * 0.6F * lift(step + Mth.PI);
            to.elbows(-0.35F - 0.35F * fast);
            to.roll = 0.10F * fast * Mth.sin(step);
            to.pitch = -0.07F * fast;
            to.across = 0.8F * fast * Mth.sin(step);
            Stance.set(to.body, 0, 0.2F * fast * Mth.cos(step), 0);
        }
    },
    MARCH {
        @Override
        void pose(Stance to, float step, float fast) {
            float right = Math.max(0, Mth.sin(step));
            float left = Math.max(0, -Mth.sin(step));
            Stance.set(to.rightLeg, -1.3F * right * fast, 0, 0);
            Stance.set(to.leftLeg, -1.3F * left * fast, 0, 0);
            to.bend[Joints.RIGHT_LEG] = 1.35F * right * fast;
            to.bend[Joints.LEFT_LEG] = 1.35F * left * fast;
            Stance.set(to.rightArm, (-1.0F * left + 0.55F * right) * fast, 0, 0.04F);
            Stance.set(to.leftArm, (-1.0F * right + 0.55F * left) * fast, 0, -0.04F);
            to.elbows(-0.25F * fast);
            to.pitch = -0.04F * fast;
        }
    },
    HOP {
        @Override
        void pose(Stance to, float step, float fast) {
            float beat = Math.abs(Mth.sin(step));
            limbs(to, step, 0.75F * fast, 0.9F * fast);
            to.bend[Joints.RIGHT_LEG] = fast * 1.35F * lift(step);
            to.bend[Joints.LEFT_LEG] = fast * 1.35F * lift(step + Mth.PI);
            to.elbows(-0.7F * fast);
            to.down = -4.2F * fast * beat;
            to.roll = 0.07F * fast * Mth.cos(step);
            Stance.set(to.head, 0, 0, -0.08F * fast * Mth.cos(step));
        }
    },
    SNEAK {
        @Override
        void pose(Stance to, float step, float fast) {
            limbs(to, step, 0.55F * fast, 0);
            to.rightLeg[Stance.X] -= 0.45F * fast;
            to.leftLeg[Stance.X] -= 0.45F * fast;
            to.bend[Joints.RIGHT_LEG] = fast * (0.75F + 0.9F * lift(step));
            to.bend[Joints.LEFT_LEG] = fast * (0.75F + 0.9F * lift(step + Mth.PI));
            to.arms(-0.95F * fast, 0.15F, 0.12F);
            to.elbows(-1.55F * fast);
            to.rightArm[Stance.X] += 0.18F * fast * Mth.sin(step);
            to.leftArm[Stance.X] -= 0.18F * fast * Mth.sin(step);
            to.pitch = 0.20F * fast;
            to.down = 1.0F * fast;
        }
    };

    /** @param step how far it has walked, in radians: a step of each foot in every turn */
    abstract void pose(Stance to, float step, float fast);

    /** How much a leg is folded: only while it goes forwards. */
    static float lift(float step) {
        return Math.max(0, Mth.sin(step - 0.35F));
    }

    static void limbs(Stance to, float step, float legs, float arms) {
        Stance.set(to.rightLeg, Mth.cos(step) * legs, 0, 0);
        Stance.set(to.leftLeg, -Mth.cos(step) * legs, 0, 0);
        Stance.set(to.rightArm, -Mth.cos(step) * arms, 0, 0.05F);
        Stance.set(to.leftArm, Mth.cos(step) * arms, 0, -0.05F);
    }
}
