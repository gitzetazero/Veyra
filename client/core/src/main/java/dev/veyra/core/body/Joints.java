// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.body;

import dev.veyra.core.mixin.CubeDeformationAccessor;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * Elbows and knees. Each arm and leg of the player's model is cut in two halves, the second one hanging from the first.
 * While nothing bends them they look exactly as the whole ones.
 */
public final class Joints {
    public static final int RIGHT_ARM = 0;
    public static final int LEFT_ARM = 1;
    public static final int RIGHT_LEG = 2;
    public static final int LEFT_LEG = 3;

    /** What the second halves are called, by the order above. */
    public static final String[] NAMES = {"veyra_right_elbow", "veyra_left_elbow", "veyra_right_knee", "veyra_left_knee"
    };

    static final String[] SLEEVES = {"veyra_right_sleeve", "veyra_left_sleeve", "veyra_right_pants", "veyra_left_pants"
    };

    private static final Set<Direction> ALL = EnumSet.allOf(Direction.class);
    private static final Set<Direction> NO_END = EnumSet.complementOf(EnumSet.of(Direction.UP));
    private static final Set<Direction> END = EnumSet.of(Direction.UP);

    private Joints() {}

    /** A model with elbows and knees, or one of another kind, without them. */
    public interface Bends {
        @Nullable
        ModelPart veyra$joint(int which);

        @Nullable
        ModelPart veyra$sleeve(int which);
    }

    /** Cuts the arms and legs of the model that the game has just made. */
    public static void cut(MeshDefinition mesh, CubeDeformation deformation, boolean slim) {
        PartDefinition root = mesh.getRoot();
        float grow = grow(deformation);
        float over = grow + 0.25F;
        float wide = slim ? 3 : 4;
        float right = slim ? -2 : -3;
        half(root, "right_arm", 0, 40, 16, right, -2, wide, false, grow, "right_sleeve", 40, 32, over);
        half(root, "left_arm", 1, 32, 48, -1, -2, wide, false, grow, "left_sleeve", 48, 48, over);
        half(root, "right_leg", 2, 0, 16, -2, 0, 4, false, grow, "right_pants", 0, 32, over);
        half(root, "left_leg", 3, 16, 48, -2, 0, 4, false, grow, "left_pants", 0, 48, over);
    }

    /** The same for what is worn over it, whose left side is the right one in a mirror. */
    public static ArmorModelSet<MeshDefinition> cut(
            ArmorModelSet<MeshDefinition> armor, CubeDeformation inner, CubeDeformation outer) {
        arms(armor.chest().getRoot(), grow(outer));
        legs(armor.legs().getRoot(), grow(inner) - 0.1F);
        legs(armor.feet().getRoot(), grow(outer) - 0.1F);
        return armor;
    }

    /** Looks for the second halves of a model's limbs. Models of other kinds do not have them. */
    public static void find(ModelPart[] limbs, @Nullable ModelPart[] joints, @Nullable ModelPart[] sleeves) {
        for (int i = 0; i < limbs.length; i++) {
            if (limbs[i].hasChild(NAMES[i])) {
                joints[i] = limbs[i].getChild(NAMES[i]);
                sleeves[i] = joints[i].hasChild(SLEEVES[i]) ? joints[i].getChild(SLEEVES[i]) : null;
            }
        }
    }

    private static void arms(PartDefinition root, float grow) {
        half(root, "right_arm", 0, 40, 16, -3, -2, 4, false, grow, null, 0, 0, 0);
        half(root, "left_arm", 1, 40, 16, -1, -2, 4, true, grow, null, 0, 0, 0);
    }

    private static void legs(PartDefinition root, float grow) {
        half(root, "right_leg", 2, 0, 16, -2, 0, 4, false, grow, null, 0, 0, 0);
        half(root, "left_leg", 3, 0, 16, -2, 0, 4, true, grow, null, 0, 0, 0);
    }

    private static float grow(CubeDeformation deformation) {
        return ((CubeDeformationAccessor) (Object) deformation).veyra$grow();
    }

    private static void half(
            PartDefinition root,
            String limb,
            int which,
            int u,
            int v,
            float x,
            float y,
            float wide,
            boolean mirror,
            float grow,
            @Nullable String sleeve,
            int overU,
            int overV,
            float over) {
        PartPose pose = switch (which) {
            case RIGHT_ARM -> PartPose.offset(-5, 2, 0);
            case LEFT_ARM -> PartPose.offset(5, 2, 0);
            case RIGHT_LEG -> PartPose.offset(-1.9F, 12, 0);
            default -> PartPose.offset(1.9F, 12, 0);
        };
        PartDefinition upper = root.addOrReplaceChild(limb, upper(u, v, x, y, wide, mirror, grow), pose);
        PartDefinition lower =
                upper.addOrReplaceChild(NAMES[which], lower(u, v, x, wide, mirror, grow), PartPose.offset(0, y + 6, 0));
        if (sleeve != null) {
            upper.addOrReplaceChild(sleeve, upper(overU, overV, x, y, wide, false, over), PartPose.ZERO);
            lower.addOrReplaceChild(SLEEVES[which], lower(overU, overV, x, wide, false, over), PartPose.ZERO);
        }
    }

    /** Boxes without some of their faces, which the game's own builder does not make when they also grow. */
    private static final class Boxes extends CubeListBuilder {
        private final List<CubeDefinition> all = new ArrayList<>();
        private final boolean mirror;

        Boxes(boolean mirror) {
            this.mirror = mirror;
        }

        Boxes add(
                float u,
                float v,
                float x,
                float y,
                float wide,
                float tall,
                float grow,
                float growY,
                Set<Direction> faces) {
            CubeDeformation more = new CubeDeformation(grow, growY, grow);
            all.add(new CubeDefinition(null, u, v, x, y, -2, wide, tall, 4, more, mirror, 1, 1, faces));
            return this;
        }

        @Override
        public List<CubeDefinition> getCubes() {
            return List.copyOf(all);
        }
    }

    /** It grows upwards only, so that the two halves meet and are not one inside the other. */
    private static CubeListBuilder upper(float u, float v, float x, float y, float wide, boolean mirror, float grow) {
        return new Boxes(mirror).add(u, v, x, y - grow / 2, wide, 6, grow, grow / 2, ALL);
    }

    /** Its end is drawn apart, because in the picture of the skin it is not next to the rest. */
    private static CubeListBuilder lower(float u, float v, float x, float wide, boolean mirror, float grow) {
        return new Boxes(mirror)
                .add(u, v + 6, x, grow / 2, wide, 6, grow, grow / 2, NO_END)
                .add(u, v, x, 6, wide, 0, grow, grow, END);
    }
}
