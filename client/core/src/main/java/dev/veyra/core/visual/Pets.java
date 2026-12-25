// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import dev.veyra.core.option.Tint;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.visual.Figure.Box;
import net.minecraft.util.Mth;

/** The creatures that can go with the player. All of them are VEYRA's own. */
enum Pets {
    CAT(false) {
        @Override
        Figure make(int one, int two) {
            int fur = 0xFF2C313C;
            int dark = 0xFF1F232C;
            return new Figure.Maker()
                    .part(
                            "body",
                            "all",
                            0,
                            0,
                            0,
                            box(-2.5F, -6, -4.5F, 5, 4, 9, fur),
                            box(-2.7F, -6.2F, -4.7F, 5.4F, 2, 1, two))
                    .part(
                            "head",
                            "body",
                            0,
                            -5.5F,
                            -4,
                            box(-3, -4, -4, 6, 5, 5, fur),
                            box(-3, -6, -1.5F, 2, 2, 1, fur),
                            box(1, -6, -1.5F, 2, 2, 1, fur),
                            box(-2.5F, -5.5F, -1.6F, 1, 1.5F, 0.2F, two),
                            box(1.5F, -5.5F, -1.6F, 1, 1.5F, 0.2F, two),
                            box(-2.2F, -2.2F, -4.1F, 1.2F, 1.4F, 0.2F, one),
                            box(1, -2.2F, -4.1F, 1.2F, 1.4F, 0.2F, one),
                            box(-1.5F, -1, -4.6F, 3, 2, 1, 0xFF4A505E),
                            box(-0.5F, -1.1F, -4.8F, 1, 0.7F, 0.4F, 0xFFFF9BB0))
                    .part("tail", "body", 0, -5.4F, 4.2F, box(-0.5F, -0.5F, 0, 1, 1, 5, fur))
                    .part("tail2", "tail", 0, 0, 4.8F, box(-0.5F, -0.5F, 0, 1, 1, 4, two))
                    .part("right_foot", "body", -1.5F, -2.2F, -3.2F, box(-0.8F, 0, -0.8F, 1.6F, 2.2F, 1.6F, dark))
                    .part("left_foot", "body", 1.5F, -2.2F, -3.2F, box(-0.8F, 0, -0.8F, 1.6F, 2.2F, 1.6F, dark))
                    .part("right_back", "body", -1.5F, -2.2F, 3.2F, box(-0.8F, 0, -0.8F, 1.6F, 2.2F, 1.6F, dark))
                    .part("left_back", "body", 1.5F, -2.2F, 3.2F, box(-0.8F, 0, -0.8F, 1.6F, 2.2F, 1.6F, dark))
                    .make("pet_cat");
        }

        @Override
        void move(Figure.Pose to, float t, float step, float fast) {
            legs(to, step, fast);
            to.part("tail").xRot = 0.75F + 0.12F * Mth.sin(t * 1.7F);
            to.part("tail").yRot = 0.35F * Mth.sin(t * 2.1F);
            to.part("tail2").xRot = 0.55F;
            to.part("tail2").yRot = 0.45F * Mth.sin(t * 2.1F - 0.9F);
            to.part("head").zRot = 0.10F * Mth.sin(t * 0.8F);
            to.part("head").xRot = -0.14F;
        }
    },
    DRAGON(true) {
        @Override
        Figure make(int one, int two) {
            int skin = Colors.mix(two, 0xFF10131A, 0.35F);
            int belly = Colors.mix(one, 0xFFFFFFFF, 0.35F);
            int horn = 0xFFE9E3D4;
            return new Figure.Maker()
                    .part(
                            "body",
                            "all",
                            0,
                            -4,
                            0,
                            box(-2.5F, -5, -4, 5, 5, 8, skin),
                            box(-1.8F, -0.6F, -4.1F, 3.6F, 0.8F, 8, belly),
                            box(-0.5F, -6, -3, 1, 1, 1.4F, one),
                            box(-0.5F, -6, -0.6F, 1, 1, 1.4F, one),
                            box(-0.5F, -6, 1.8F, 1, 1, 1.4F, one))
                    .part(
                            "head",
                            "body",
                            0,
                            -4,
                            -4,
                            box(-3, -4, -5, 6, 5, 5.5F, skin),
                            box(-2, -1.6F, -7.5F, 4, 2.6F, 3, skin),
                            box(-1.4F, -1.9F, -7.7F, 0.8F, 0.6F, 0.6F, one),
                            box(0.6F, -1.9F, -7.7F, 0.8F, 0.6F, 0.6F, one),
                            box(-3.1F, -2.6F, -4.2F, 0.3F, 1.5F, 1.5F, 0xFFFFFFFF),
                            box(2.8F, -2.6F, -4.2F, 0.3F, 1.5F, 1.5F, 0xFFFFFFFF),
                            box(-3.2F, -2.3F, -4.2F, 0.3F, 1.1F, 0.8F, 0xFF11141A),
                            box(2.9F, -2.3F, -4.2F, 0.3F, 1.1F, 0.8F, 0xFF11141A),
                            box(-2.4F, -6.6F, -1.2F, 1, 2.8F, 1, horn),
                            box(1.4F, -6.6F, -1.2F, 1, 2.8F, 1, horn))
                    .part(
                            "right_wing",
                            "body",
                            -2.2F,
                            -4.6F,
                            -1,
                            box(-8, -0.4F, -1, 8, 0.8F, 1, skin),
                            box(-7.5F, -0.15F, 0, 7.5F, 0.3F, 5, one))
                    .part(
                            "left_wing",
                            "body",
                            2.2F,
                            -4.6F,
                            -1,
                            box(0, -0.4F, -1, 8, 0.8F, 1, skin),
                            box(0, -0.15F, 0, 7.5F, 0.3F, 5, one))
                    .part("tail", "body", 0, -3, 4, box(-1.4F, -1.3F, 0, 2.8F, 2.6F, 4, skin))
                    .part("tail2", "tail", 0, 0, 3.8F, box(-0.9F, -0.8F, 0, 1.8F, 1.7F, 4, skin))
                    .part("tail3", "tail2", 0, 0, 3.8F, box(-0.4F, -1.5F, 0, 0.8F, 3, 2.4F, one))
                    .part("right_foot", "body", -1.5F, -0.4F, -2.4F, box(-0.9F, 0, -1, 1.8F, 2, 2, skin))
                    .part("left_foot", "body", 1.5F, -0.4F, -2.4F, box(-0.9F, 0, -1, 1.8F, 2, 2, skin))
                    .part("right_back", "body", -1.5F, -0.4F, 2.4F, box(-0.9F, 0, -1, 1.8F, 2, 2, skin))
                    .part("left_back", "body", 1.5F, -0.4F, 2.4F, box(-0.9F, 0, -1, 1.8F, 2, 2, skin))
                    .make("pet_dragon");
        }

        @Override
        void move(Figure.Pose to, float t, float step, float fast) {
            float beat = Mth.sin(t * 9);
            to.part("right_wing").zRot = 0.25F + 0.75F * beat;
            to.part("left_wing").zRot = -0.25F - 0.75F * beat;
            to.part("right_wing").yRot = 0.20F;
            to.part("left_wing").yRot = -0.20F;
            to.part("body").y -= 0.5F * beat;
            to.part("body").xRot = 0.18F * fast;
            wag(to, t);
            for (String foot : new String[] {"right_foot", "left_foot", "right_back", "left_back"}) {
                to.part(foot).xRot = 0.5F + 0.1F * Mth.sin(t * 3);
            }
            to.part("head").xRot = -0.10F + 0.08F * Mth.sin(t * 1.9F);
        }
    },
    GHOST(true) {
        @Override
        Figure make(int one, int two) {
            int cloth = Colors.mix(one, 0xFFFFFFFF, 0.62F);
            int shade = Colors.mix(two, 0xFFFFFFFF, 0.45F);
            return new Figure.Maker()
                    .part(
                            "body",
                            "all",
                            0,
                            -5,
                            0,
                            box(-3.5F, -7, -3.5F, 7, 7, 7, cloth),
                            box(-2.8F, -8, -2.8F, 5.6F, 1, 5.6F, cloth),
                            box(-2.3F, -5, -3.7F, 1.4F, 2.4F, 0.3F, 0xFF161A24),
                            box(0.9F, -5, -3.7F, 1.4F, 2.4F, 0.3F, 0xFF161A24),
                            box(-0.6F, -2.2F, -3.7F, 1.2F, 1.2F, 0.3F, 0xFF161A24),
                            box(-3.1F, -2.4F, -3.65F, 1.1F, 0.7F, 0.2F, two),
                            box(2, -2.4F, -3.65F, 1.1F, 0.7F, 0.2F, two))
                    .part("right_foot", "body", -1.75F, 0, -1.75F, box(-1.6F, 0, -1.6F, 3.2F, 2.4F, 3.2F, shade))
                    .part("left_foot", "body", 1.75F, 0, -1.75F, box(-1.6F, 0, -1.6F, 3.2F, 1.6F, 3.2F, shade))
                    .part("right_back", "body", -1.75F, 0, 1.75F, box(-1.6F, 0, -1.6F, 3.2F, 1.6F, 3.2F, shade))
                    .part("left_back", "body", 1.75F, 0, 1.75F, box(-1.6F, 0, -1.6F, 3.2F, 2.4F, 3.2F, shade))
                    .part("right_arm", "body", -3.4F, -3, 0, box(-1.6F, -0.8F, -0.8F, 1.8F, 1.6F, 1.6F, cloth))
                    .part("left_arm", "body", 3.4F, -3, 0, box(-0.2F, -0.8F, -0.8F, 1.8F, 1.6F, 1.6F, cloth))
                    .make("pet_ghost");
        }

        @Override
        void move(Figure.Pose to, float t, float step, float fast) {
            to.part("body").xRot = 0.35F * fast;
            to.part("body").zRot = 0.08F * Mth.sin(t * 1.8F);
            int i = 0;
            for (String piece : new String[] {"right_foot", "left_foot", "right_back", "left_back"}) {
                to.part(piece).y += 0.45F * Mth.sin(t * 4 + 1.7F * i);
                to.part(piece).xRot = 0.5F * fast + 0.10F * Mth.sin(t * 4 + 1.7F * i++);
            }
            to.part("right_arm").zRot = 0.35F + 0.35F * Mth.sin(t * 3);
            to.part("left_arm").zRot = -0.35F - 0.35F * Mth.sin(t * 3 + 1);
        }
    },
    ROBOT(true) {
        @Override
        Figure make(int one, int two) {
            int shell = 0xFFE6EAEE;
            int steel = 0xFF8D96A3;
            int screen = 0xFF10141B;
            return new Figure.Maker()
                    .part(
                            "body",
                            "all",
                            0,
                            -3,
                            0,
                            box(-2.5F, -4, -2, 5, 4, 4, shell),
                            box(-1.5F, 0, -1.5F, 3, 1, 3, steel),
                            box(-0.8F, -2.6F, -2.2F, 1.6F, 1.2F, 0.3F, two))
                    .part(
                            "head",
                            "body",
                            0,
                            -4.4F,
                            0,
                            box(-4, -5, -3.2F, 8, 5, 6.4F, shell),
                            box(-3.3F, -4.3F, -3.4F, 6.6F, 3.6F, 0.3F, screen),
                            box(-2.3F, -3.4F, -3.6F, 1.4F, 1.6F, 0.3F, one),
                            box(0.9F, -3.4F, -3.6F, 1.4F, 1.6F, 0.3F, one),
                            box(-0.6F, -1.7F, -3.6F, 1.2F, 0.4F, 0.3F, one),
                            box(-4.6F, -3.4F, -1.2F, 0.7F, 2.4F, 2.4F, steel),
                            box(3.9F, -3.4F, -1.2F, 0.7F, 2.4F, 2.4F, steel),
                            box(-0.3F, -7, -0.3F, 0.6F, 2, 0.6F, steel),
                            box(-0.8F, -8.2F, -0.8F, 1.6F, 1.6F, 1.6F, two))
                    .part("right_arm", "body", -2.7F, -3.4F, 0, box(-1.2F, 0, -0.7F, 1.2F, 3.2F, 1.4F, steel))
                    .part("left_arm", "body", 2.7F, -3.4F, 0, box(0, 0, -0.7F, 1.2F, 3.2F, 1.4F, steel))
                    .part(
                            "fire",
                            "body",
                            0,
                            1,
                            0,
                            box(-0.9F, 0, -0.9F, 1.8F, 1.6F, 1.8F, one),
                            box(-0.5F, 1.4F, -0.5F, 1, 1.2F, 1, two))
                    .make("pet_robot");
        }

        @Override
        void move(Figure.Pose to, float t, float step, float fast) {
            to.part("body").xRot = 0.30F * fast;
            to.part("head").yRot = 0.35F * Mth.sin(t * 0.9F) * (1 - fast);
            to.part("head").zRot = 0.08F * Mth.sin(t * 1.6F);
            to.part("right_arm").xRot = 0.5F * fast + 0.25F * Mth.sin(t * 2.3F);
            to.part("left_arm").xRot = 0.5F * fast - 0.25F * Mth.sin(t * 2.3F);
            to.part("right_arm").zRot = 0.22F;
            to.part("left_arm").zRot = -0.22F;
            to.part("fire").yScale = 0.9F + 0.35F * Mth.sin(t * 31) * Mth.sin(t * 17);
        }
    },
    PENGUIN(false) {
        @Override
        Figure make(int one, int two) {
            int coat = 0xFF1D2430;
            int beak = 0xFFFFA63D;
            return new Figure.Maker()
                    .part(
                            "body",
                            "all",
                            0,
                            -0.8F,
                            0,
                            box(-3, -7, -2.5F, 6, 7, 5, coat),
                            box(-2.2F, -6.4F, -2.7F, 4.4F, 6, 0.3F, 0xFFF4F6F8),
                            box(-3.3F, -7.6F, -2.8F, 6.6F, 1.4F, 5.6F, two),
                            box(1, -6.6F, -3.3F, 1.6F, 3.4F, 0.6F, two))
                    .part(
                            "head",
                            "body",
                            0,
                            -7.4F,
                            0,
                            box(-2.6F, -4.4F, -2.6F, 5.2F, 4.6F, 5.2F, coat),
                            box(-2, -3.2F, -2.8F, 4, 3, 0.3F, 0xFFF4F6F8),
                            box(-1.6F, -2.8F, -3, 0.9F, 1.2F, 0.3F, 0xFF11141A),
                            box(0.7F, -2.8F, -3, 0.9F, 1.2F, 0.3F, 0xFF11141A),
                            box(-0.8F, -1.7F, -4.2F, 1.6F, 0.9F, 1.5F, beak),
                            box(-0.3F, -5.6F, -0.3F, 0.6F, 1.4F, 0.6F, one))
                    .part("right_wing", "body", -3, -6, 0, box(-0.8F, 0, -1.4F, 0.8F, 4.6F, 2.8F, coat))
                    .part("left_wing", "body", 3, -6, 0, box(0, 0, -1.4F, 0.8F, 4.6F, 2.8F, coat))
                    .part("right_foot", "all", -1.5F, -0.8F, 0, box(-1.1F, 0, -2.2F, 2.2F, 0.8F, 3, beak))
                    .part("left_foot", "all", 1.5F, -0.8F, 0, box(-1.1F, 0, -2.2F, 2.2F, 0.8F, 3, beak))
                    .make("pet_penguin");
        }

        @Override
        void move(Figure.Pose to, float t, float step, float fast) {
            float a = step * 2.2F;
            to.part("body").zRot = 0.20F * fast * Mth.sin(a) + 0.02F * Mth.sin(t * 2);
            to.part("right_wing").zRot = 0.18F + 0.5F * fast + 0.10F * Mth.sin(t * 3) + 0.2F * fast * Mth.sin(a * 2);
            to.part("left_wing").zRot = -0.18F - 0.5F * fast - 0.10F * Mth.sin(t * 3) + 0.2F * fast * Mth.sin(a * 2);
            to.part("right_foot").y -= Math.max(0, 1.4F * fast * Mth.sin(a));
            to.part("left_foot").y -= Math.max(0, -1.4F * fast * Mth.sin(a));
            to.part("right_foot").z -= 1.2F * fast * Mth.cos(a);
            to.part("left_foot").z += 1.2F * fast * Mth.cos(a);
            to.part("head").yRot = 0.45F * Mth.sin(t * 0.7F) * (1 - fast);
        }
    },
    CLOUD(true) {
        @Override
        Figure make(int one, int two) {
            int white = 0xFFF5F8FC;
            int low = Colors.mix(white, two, 0.28F);
            int dark = 0xFF2A3140;
            return new Figure.Maker()
                    .part(
                            "body",
                            "all",
                            0,
                            -6,
                            0,
                            box(-6, -3, -2.6F, 12, 4, 5.6F, white),
                            box(-4, -5.5F, -2.2F, 5, 4, 4.6F, white),
                            box(0, -4.6F, -2.4F, 4.6F, 3.4F, 4.8F, white),
                            box(-5, 0.6F, -2.2F, 10, 1, 4.6F, low),
                            box(-2.3F, -1.9F, -2.8F, 1, 1.4F, 0.3F, dark),
                            box(1.3F, -1.9F, -2.8F, 1, 1.4F, 0.3F, dark),
                            box(-0.6F, -0.8F, -2.8F, 1.2F, 0.5F, 0.3F, dark),
                            box(-3.7F, -0.8F, -2.75F, 1.3F, 0.7F, 0.2F, 0xFFFFB3C6),
                            box(2.4F, -0.8F, -2.75F, 1.3F, 0.7F, 0.2F, 0xFFFFB3C6))
                    .part("drop0", "all", -3, -4, 0.4F, box(-0.35F, 0, -0.35F, 0.7F, 1.6F, 0.7F, one))
                    .part("drop1", "all", 0.4F, -4, -0.6F, box(-0.35F, 0, -0.35F, 0.7F, 1.6F, 0.7F, two))
                    .part("drop2", "all", 3.4F, -4, 0.6F, box(-0.35F, 0, -0.35F, 0.7F, 1.6F, 0.7F, one))
                    .make("pet_cloud");
        }

        @Override
        void move(Figure.Pose to, float t, float step, float fast) {
            to.part("body").xScale = 1 + 0.03F * Mth.sin(t * 2.4F);
            to.part("body").yScale = 1 - 0.05F * Mth.sin(t * 2.4F);
            to.part("body").zRot = 0.06F * Mth.sin(t * 1.3F);
            for (int i = 0; i < 3; i++) {
                float fall = Mth.frac(t * 0.9F + i * 0.37F);
                var drop = to.part("drop" + i);
                drop.y += 7 * fall * fall;
                float size = Math.min(1, 6 * fall) * Math.min(1, 4 * (1 - fall));
                drop.xScale = size;
                drop.yScale = size;
                drop.zScale = size;
            }
        }
    };

    /** Whether it goes through the air and not over the ground. */
    final boolean flies;

    Pets(boolean flies) {
        this.flies = flies;
    }

    abstract Figure make(int one, int two);

    /**
     * @param step how far it has gone
     * @param fast from 0, still, to 1
     */
    abstract void move(Figure.Pose to, float t, float step, float fast);

    static Box box(float x, float y, float z, float wide, float high, float deep, int color) {
        return new Box(x, y, z, wide, high, deep, color);
    }

    static void legs(Figure.Pose to, float step, float fast) {
        float swing = 0.9F * fast * Mth.sin(step * 4);
        to.part("right_foot").xRot = swing;
        to.part("left_back").xRot = swing;
        to.part("left_foot").xRot = -swing;
        to.part("right_back").xRot = -swing;
        to.part("body").y -= 0.35F * fast * Math.abs(Mth.sin(step * 4));
    }

    static void wag(Figure.Pose to, float t) {
        to.part("tail").yRot = 0.28F * Mth.sin(t * 2.6F);
        to.part("tail").xRot = -0.20F + 0.10F * Mth.sin(t * 1.9F);
        to.part("tail2").yRot = 0.32F * Mth.sin(t * 2.6F - 0.9F);
        to.part("tail3").yRot = 0.30F * Mth.sin(t * 2.6F - 1.7F);
    }

    static int key(Tint tint) {
        return tint.index() == Tint.RAINBOW ? tint.at(0) & 0xC0C0C0 : tint.index() * 1000 + (int) (tint.hue() * 255);
    }
}
