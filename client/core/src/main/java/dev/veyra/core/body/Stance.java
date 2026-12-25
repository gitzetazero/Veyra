// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** How a body is: every angle of it, in radians. It is mixed with what the game would do. */
final class Stance {
    static final int X = 0;
    static final int Y = 1;
    static final int Z = 2;

    final float[] head = new float[3];
    final float[] body = new float[3];
    final float[] rightArm = new float[3];
    final float[] leftArm = new float[3];
    final float[] rightLeg = new float[3];
    final float[] leftLeg = new float[3];
    /** Elbows and knees, by the order of {@link Joints}. */
    final float[] bend = new float[4];
    /** Elbows and knees to the side. */
    final float[] side = new float[4];

    /** Of the whole body, in the units of the model, where a block has 16. Down is positive. */
    float down;

    float across;
    float pitch;
    float yaw;
    float roll;

    static void set(float[] part, float x, float y, float z) {
        part[X] = x;
        part[Y] = y;
        part[Z] = z;
    }

    void arms(float x, float y, float z) {
        set(rightArm, x, y, z);
        set(leftArm, x, -y, -z);
    }

    void legs(float x, float y, float z) {
        set(rightLeg, x, y, z);
        set(leftLeg, x, -y, -z);
    }

    void elbows(float angle) {
        bend[Joints.RIGHT_ARM] = angle;
        bend[Joints.LEFT_ARM] = angle;
    }

    void knees(float angle) {
        bend[Joints.RIGHT_LEG] = angle;
        bend[Joints.LEFT_LEG] = angle;
    }

    void clear() {
        for (float[] part : new float[][] {head, body, rightArm, leftArm, rightLeg, leftLeg, bend, side}) {
            java.util.Arrays.fill(part, 0);
        }
        down = 0;
        across = 0;
        pitch = 0;
        yaw = 0;
        roll = 0;
    }

    /**
     * Puts a body this way, all of it or a part.
     *
     * @param legs how much elbows and knees can bend: what covers them does not
     */
    void put(HumanoidModel<?> model, float part, boolean arms, boolean look, float elbows, float knees) {
        if (!look) {
            turn(model.head, head, part);
        }
        turn(model.body, body, part);
        if (arms) {
            turn(model.rightArm, rightArm, part);
            turn(model.leftArm, leftArm, part);
        }
        turn(model.rightLeg, rightLeg, part);
        turn(model.leftLeg, leftLeg, part);
        if (model instanceof Joints.Bends bends) {
            for (int i = 0; i < 4; i++) {
                ModelPart joint = bends.veyra$joint(i);
                if (joint != null && (arms || i >= 2)) {
                    float much = part * (i < 2 ? elbows : knees);
                    joint.xRot = bend[i] * much;
                    joint.zRot = side[i] * much;
                }
            }
        }
        // The body turns around the feet, which are 24 units below its root.
        ModelPart root = model.root();
        float leanX = pitch * part;
        float leanZ = roll * part;
        root.xRot += leanX;
        root.yRot += yaw * part;
        root.zRot += leanZ;
        root.y += down * part + 24 * (1 - Mth.cos(leanX) * Mth.cos(leanZ));
        root.z -= 24 * Mth.sin(leanX);
        root.x += across * part + 24 * Mth.sin(leanZ);
    }

    private static void turn(ModelPart part, float[] to, float much) {
        part.xRot = Mth.rotLerpRad(much, part.xRot, to[X]);
        part.yRot = Mth.rotLerpRad(much, part.yRot, to[Y]);
        part.zRot = Mth.rotLerpRad(much, part.zRot, to[Z]);
    }
}
