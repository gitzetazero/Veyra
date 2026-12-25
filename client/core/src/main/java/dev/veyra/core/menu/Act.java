// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.menu;

import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Motion;
import dev.veyra.core.visual.Glow;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * A way for the player to come to the first screen, or to leave it. Everything follows from the moment, in milliseconds,
 * so nothing is kept between one picture and the next. Heights and places are parts of the height of the screen.
 */
abstract class Act {
    static final int GREEN = 0xFF5CF2C0;
    static final int BLUE = 0xFF5AA8FF;
    static final int VIOLET = 0xFFA07BFF;
    static final int WHITE = 0xFFE8FFF6;

    /** The game's parts of a body, in the order that every pose has them. */
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    /** The name of its sound, which `tools/entrances.mjs` makes with the same moments. */
    final String sound;

    /** When everything is still. */
    final float end;

    Act(String sound, float end) {
        this.sound = sound;
        this.end = end;
    }

    /** How close the picture is, from 0 to 1. */
    abstract float near(float moment);

    /** Whether there is somebody to see. */
    boolean there(float moment) {
        return moment > 0;
    }

    /** How far the feet are from the ground. */
    float lift(float moment) {
        return 0;
    }

    /** How far to the right of its place. */
    float aside(float moment) {
        return 0;
    }

    float size(float moment) {
        return 1;
    }

    /** How much more the body is turned, in degrees. */
    float turned(float moment) {
        return 0;
    }

    /** The ground trembles. */
    float shake(float moment) {
        return 0;
    }

    /** The part of the body that is seen, from the feet, 0, to the head, 1. */
    float from(float moment) {
        return 0;
    }

    float until(float moment) {
        return 1;
    }

    /** Moves the body, which is standing and breathing at first. */
    abstract void pose(ModelPart root, float moment, float seconds);

    /** What is behind the player. Everything is in pixels, and `ground` is where the feet will be. */
    void behind(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {}

    void before(Canvas canvas, float moment, float middle, float ground, float feet, float high, float seconds) {}

    /** From 0 to 1 between two moments, slowly at both ends. */
    static float soft(float moment, float first, float last) {
        float time = Math.clamp((moment - first) / (last - first), 0, 1);
        return time * time * (3 - 2 * time);
    }

    /** From 0 to 1 between two moments, fast at first. */
    static float quick(float moment, float first, float last) {
        return moment <= first ? 0 : Motion.ease((moment - first) / (last - first));
    }

    /** The body as it is when nothing happens to it. */
    static void stand(ModelPart root, float amount, float seconds) {
        root.resetPose();
        for (String part : PARTS) {
            root.getChild(part).resetPose();
        }
        ModelPart right = root.getChild("right_arm");
        ModelPart left = root.getChild("left_arm");
        right.zRot += amount * (0.06F + 0.025F * Mth.sin(seconds * 1.6F));
        left.zRot -= amount * (0.06F + 0.025F * Mth.sin(seconds * 1.6F));
        right.xRot += amount * 0.03F * Mth.sin(seconds * 1.1F);
        left.xRot -= amount * 0.03F * Mth.sin(seconds * 1.1F);
    }

    /** For each part of `pose`: how much lower, how much further back, and its turns around x and z. */
    static void add(ModelPart root, float[][] pose, float amount) {
        for (int i = 0; i < PARTS.length; i++) {
            ModelPart part = root.getChild(PARTS[i]);
            part.y += amount * pose[i][0];
            part.z += amount * pose[i][1];
            part.xRot += amount * pose[i][2];
            part.zRot += amount * pose[i][3];
        }
    }

    /** Turns the whole body head over heels, around its middle. */
    static void tumble(ModelPart root, float angle) {
        root.xRot += angle;
        root.y += 12 - 12 * Mth.cos(angle);
        root.z -= 12 * Mth.sin(angle);
    }

    /** The light that stays with the player. */
    static void halo(Canvas canvas, float near, float middle, float high, float seconds) {
        if (near <= 0) {
            return;
        }
        float big = high * (0.50F + 0.02F * Mth.sin(seconds * 0.9F));
        show(
                canvas,
                Glow.Shape.DISC,
                middle,
                high * 0.74F,
                big,
                big * 1.05F,
                0,
                fade(GREEN, 0.20F * near),
                fade(VIOLET, 0.24F * near));
        for (int i = 0; i < 10; i++) {
            float way = Mth.frac(seconds * (0.06F + 0.03F * Mth.frac(i * 0.7F)) + i * 0.618F);
            float x = middle + (Mth.frac(i * 0.381F) - 0.5F) * high * 0.62F + high * 0.012F * Mth.sin(seconds + i * 2);
            float side = high * (0.005F + 0.005F * Mth.frac(i * 0.53F));
            int color = fade(i % 2 == 0 ? GREEN : VIOLET, 0.8F * near * Mth.sin(way * Mth.PI));
            show(canvas, Glow.Shape.DISC, x, high * (1.02F - 0.66F * way), side, side, 0, color, color);
        }
    }

    /** What flies off from a point, and falls. */
    static void burst(Canvas canvas, float after, float x, float y, float ground, float high, int count, float strong) {
        if (after <= 0 || after > 1.3F) {
            return;
        }
        for (int i = 0; i < count; i++) {
            float left = 1 - after / (0.55F + 0.7F * Mth.frac(i * 0.618F));
            if (left <= 0) {
                continue;
            }
            float angle = i * 2.399F;
            float fast = high * strong * (0.35F + 0.55F * Mth.frac(i * 0.37F));
            float px = x + Mth.cos(angle) * fast * after * (1.6F - after * 0.6F);
            float py = y - high * strong * (0.5F + 0.75F * Mth.frac(i * 0.73F)) * after + high * 0.95F * after * after;
            if (py > ground) {
                py = ground - (py - ground) * 0.3F;
            }
            float side = high * (i % 3 == 0 ? 0.020F : 0.009F) * (0.4F + 0.6F * left);
            int color = fade(i % 3 == 0 ? 0xFFFFFFFF : i % 2 == 0 ? GREEN : VIOLET, 1.6F * left);
            show(canvas, i % 3 == 0 ? Glow.Shape.SPARKLE : Glow.Shape.DISC, px, py, side, side, 0, color, color);
        }
    }

    /** A light that is only there for a moment. */
    static void flash(Canvas canvas, float after, float lasts, float x, float y, float big, float flat) {
        float left = 1 - after / lasts;
        if (after > 0 && left > 0) {
            float side = big * (0.32F + 0.68F * (1 - left));
            int color = fade(WHITE, left * left);
            show(canvas, Glow.Shape.DISC, x, y, side, side * flat, 0, color, color);
        }
    }

    /** A wave over the ground. */
    static void wave(Canvas canvas, float after, float x, float ground, float out, int color) {
        float way = after / 1.15F;
        if (way > 0 && way < 1) {
            int seen = fade(color, 1.7F * (1 - way) * (1 - way));
            show(canvas, Glow.Shape.RIPPLE, x, ground, out, out * 0.25F, way, seen, VIOLET);
        }
    }

    static int fade(int color, float amount) {
        return Glow.fade(color, amount);
    }

    /** Lightning between two points. */
    static void bolt(Canvas canvas, float x, float y, float toX, float toY, float wide, float when, int from, int to) {
        float dx = toX - x;
        float dy = toY - y;
        float far = Math.max(1, Mth.sqrt(dx * dx + dy * dy));
        float sideX = -dy / far * wide;
        float sideY = dx / far * wide;
        Glow.show(
                canvas,
                Glow.Shape.BOLT,
                x + sideX,
                y + sideY,
                toX + sideX,
                toY + sideY,
                toX - sideX,
                toY - sideY,
                x - sideX,
                y - sideY,
                when,
                from,
                to,
                to,
                from);
    }

    static void show(
            Canvas canvas,
            Glow.Shape shape,
            float x,
            float y,
            float halfWide,
            float halfHigh,
            float when,
            int from,
            int to) {
        // The second colour is as strong as the first one.
        int last = to >>> 24 == 0xFF ? from & 0xFF000000 | to & 0xFFFFFF : to;
        Glow.show(canvas, shape, x - halfWide, y - halfHigh, 2 * halfWide, 2 * halfHigh, when, from, last);
    }

    /** A line of light that breaks the ground from the middle to the outside. */
    static void crack(Canvas canvas, float x, float y, float angle, float far, float wide, float when, int color) {
        float dx = Mth.cos(angle);
        float dy = Mth.sin(angle);
        float flat = 0.26F;
        int end = color & 0xFFFFFF;
        Glow.show(
                canvas,
                Glow.Shape.BOLT,
                x - dy * wide,
                y + dx * wide * flat,
                x + dx * far - dy * wide,
                y + (dy * far + dx * wide) * flat,
                x + dx * far + dy * wide,
                y + (dy * far - dx * wide) * flat,
                x + dy * wide,
                y - dx * wide * flat,
                when,
                color,
                end,
                end,
                color);
    }
}
