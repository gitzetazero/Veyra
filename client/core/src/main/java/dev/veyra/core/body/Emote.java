// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Everything that the player can do on the spot. Only its owner sees it. */
public enum Emote {
    HELLO {
        @Override
        void pose(Stance to, float t) {
            Stance.set(to.rightArm, 0.1F, 0, 2.45F);
            to.side[Joints.RIGHT_ARM] = 0.15F + 0.55F * Mth.sin(t * 9);
            Stance.set(to.leftArm, 0, 0, -0.12F);
            to.bend[Joints.LEFT_ARM] = -0.15F;
            Stance.set(to.head, -0.05F, 0, 0.13F + 0.04F * Mth.sin(t * 4.5F));
            to.roll = 0.03F * Mth.sin(t * 4.5F);
        }
    },
    CLAP {
        @Override
        void pose(Stance to, float t) {
            float open = 0.5F + 0.5F * Mth.cos(t * 13);
            to.arms(-1.05F, 0.05F + 0.55F * open, 0);
            Stance.set(to.rightArm, -1.05F, -0.62F + 0.5F * open, 0);
            Stance.set(to.leftArm, -1.05F, 0.62F - 0.5F * open, 0);
            to.elbows(-0.55F);
            float dip = Math.abs(Mth.sin(t * 3.25F));
            to.knees(0.32F * dip);
            to.legs(-0.16F * dip, 0, 0.05F);
            to.down = 0.35F * dip;
            Stance.set(to.head, 0.12F * dip, 0, 0.08F * Mth.sin(t * 3.25F));
        }
    },
    CHEER {
        @Override
        void pose(Stance to, float t) {
            float beat = Math.abs(Mth.sin(t * 5));
            float low = 1 - beat;
            to.down = -5.5F * beat + 1.1F * low * low;
            to.arms(-0.15F, 0, 2.65F + 0.25F * Mth.sin(t * 10));
            to.side[Joints.RIGHT_ARM] = 0.35F * low;
            to.side[Joints.LEFT_ARM] = -0.35F * low;
            to.legs(-0.45F * low * low, 0, 0.05F + 0.20F * beat);
            to.knees(0.9F * low * low + 0.25F * beat);
            Stance.set(to.head, -0.25F * beat, 0, 0);
        }
    },
    ROBOT {
        @Override
        void pose(Stance to, float t) {
            // It stops at each of its positions, as machines do.
            float at = t * 2.1F;
            int step = (int) Math.floor(at);
            float part = Mth.smoothstep(Math.clamp((at - step) * 3.2F, 0, 1));
            float one = part * way(step + 1) + (1 - part) * way(step);
            float two = part * way(step + 2) + (1 - part) * way(step + 1);
            Stance.set(to.rightArm, -0.2F - 0.6F * one, 0, 0.5F + 0.5F * two);
            Stance.set(to.leftArm, -0.2F + 0.6F * one, 0, -0.5F + 0.5F * two);
            to.bend[Joints.RIGHT_ARM] = -0.8F - 0.75F * one;
            to.bend[Joints.LEFT_ARM] = -0.8F + 0.75F * one;
            Stance.set(to.head, 0, 0.6F * two, 0.12F * one);
            Stance.set(to.body, 0, 0.16F * one, 0);
            Stance.set(to.rightLeg, -0.12F - 0.12F * one, 0.1F, 0.05F);
            Stance.set(to.leftLeg, -0.12F + 0.12F * one, -0.1F, -0.05F);
            to.bend[Joints.RIGHT_LEG] = 0.24F + 0.24F * one;
            to.bend[Joints.LEFT_LEG] = 0.24F - 0.24F * one;
            to.down = 0.25F;
        }

        private static float way(int step) {
            return Math.floorMod(step, 4) < 2 ? 1 : -1;
        }
    },
    WAVE {
        @Override
        void pose(Stance to, float t) {
            // It goes in through one hand and comes out through the other.
            float a = t * 4.2F;
            Stance.set(to.rightArm, 0, 0, 1.5F + 0.42F * Mth.sin(a - 0.9F));
            to.side[Joints.RIGHT_ARM] = 0.75F * Mth.sin(a);
            Stance.set(to.leftArm, 0, 0, -1.5F + 0.42F * Mth.sin(a - 2.8F));
            to.side[Joints.LEFT_ARM] = 0.75F * Mth.sin(a - 3.7F);
            to.roll = 0.07F * Mth.sin(a - 1.8F);
            to.across = 0.9F * Mth.sin(a - 1.8F);
            Stance.set(to.head, 0, 0.35F * Mth.sin(a - 1.8F), 0.12F * Mth.sin(a - 1.8F));
            to.legs(0, 0, 0.09F);
        }
    },
    SPIN {
        @Override
        void pose(Stance to, float t) {
            to.yaw = Mth.TWO_PI * t * 1.15F;
            float up = 0.5F + 0.5F * Mth.sin(t * 2.4F);
            to.arms(0, 0, 1.45F + 1.2F * up);
            to.side[Joints.RIGHT_ARM] = 0.45F * up;
            to.side[Joints.LEFT_ARM] = -0.45F * up;
            Stance.set(to.rightLeg, -0.75F, -0.95F, 0.1F);
            to.bend[Joints.RIGHT_LEG] = 1.75F;
            Stance.set(to.leftLeg, 0, 0, 0);
            Stance.set(to.head, -0.12F, 0, 0);
            to.down = -0.9F * up;
        }
    },
    SHUFFLE {
        @Override
        void pose(Stance to, float t) {
            float a = t * 8.5F;
            float s = Mth.sin(a);
            float right = Math.max(0, s);
            float left = Math.max(0, -s);
            Stance.set(to.rightLeg, -1.05F * right + 0.30F * left, 0, 0.05F);
            Stance.set(to.leftLeg, -1.05F * left + 0.30F * right, 0, -0.05F);
            to.bend[Joints.RIGHT_LEG] = 1.5F * right + 0.1F;
            to.bend[Joints.LEFT_LEG] = 1.5F * left + 0.1F;
            Stance.set(to.rightArm, -0.7F * left + 0.55F * right, 0, 0.22F);
            Stance.set(to.leftArm, -0.7F * right + 0.55F * left, 0, -0.22F);
            to.elbows(-1.25F);
            to.down = 0.5F - 1.4F * Math.abs(s);
            to.across = 1.6F * Mth.sin(a / 4);
            to.yaw = 0.35F * Mth.sin(a / 4);
            Stance.set(to.body, 0, 0.12F * s, 0);
            Stance.set(to.head, 0.1F * Math.abs(s), 0.1F * s, 0);
        }
    },
    MEDITATE {
        @Override
        void pose(Stance to, float t) {
            to.down = -3.2F + 1.1F * Mth.sin(t * 1.4F);
            to.legs(-1.42F, 0.62F, 0);
            to.knees(2.15F);
            to.side[Joints.RIGHT_LEG] = -0.35F;
            to.side[Joints.LEFT_LEG] = 0.35F;
            to.arms(-0.5F, 0, 0.34F);
            to.elbows(-0.85F);
            Stance.set(to.head, 0.16F + 0.03F * Mth.sin(t * 1.4F), 0, 0);
        }
    },
    ROCK {
        @Override
        void pose(Stance to, float t) {
            float beat = Mth.sin(t * 7);
            Stance.set(to.leftArm, -0.95F, -0.15F, -0.62F + 0.05F * Mth.sin(t * 3.1F));
            to.bend[Joints.LEFT_ARM] = -1.0F - 0.12F * Mth.sin(t * 5.2F);
            Stance.set(to.rightArm, -0.42F + 0.26F * Mth.sin(t * 14), -0.55F, 0.08F);
            to.bend[Joints.RIGHT_ARM] = -1.05F + 0.18F * Mth.sin(t * 14);
            Stance.set(to.head, 0.28F + 0.42F * beat, 0.18F * Mth.sin(t * 1.7F), 0);
            Stance.set(to.rightLeg, -0.42F, 0.15F, 0.14F);
            Stance.set(to.leftLeg, 0.22F, -0.15F, -0.14F);
            to.bend[Joints.RIGHT_LEG] = 0.55F + 0.16F * beat;
            to.bend[Joints.LEFT_LEG] = 0.30F + 0.16F * beat;
            to.down = 0.55F + 0.3F * beat;
            to.pitch = -0.08F + 0.05F * beat;
        }
    },
    STAR {
        @Override
        void pose(Stance to, float t) {
            float pop = 1 + 0.35F * (float) Math.exp(-6 * Mth.frac(t * 0.9F));
            to.arms(0, 0, 2.15F * Math.min(pop, 1.18F));
            to.legs(0, 0, 0.42F * pop);
            to.down = 0.9F - 2.2F * (pop - 1);
            Stance.set(to.head, -0.22F, 0, 0.1F * Mth.sin(t * 5.65F));
            to.yaw = 0.22F * Mth.sin(t * 2.83F);
        }
    };

    /** Where every part of the body is `t` seconds after it began. */
    abstract void pose(Stance to, float t);

    public Component title() {
        return Component.translatable("veyra.emote." + name().toLowerCase(Locale.ROOT));
    }
}
