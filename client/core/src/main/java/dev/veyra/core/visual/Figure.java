// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Something made of boxes, each of one colour. It paints its own picture, so that the game draws it as any of its
 * creatures, with the light of the place where it is.
 */
final class Figure {
    /** Side of the picture where the colours of all the boxes are. */
    private static final int SIDE = 128;

    /** Its feet are where the game's models have them. */
    private static final float FEET = 24;

    /** A box: a corner, its size and its colour. Up is negative, as in the game's models. */
    record Box(float x, float y, float z, float wide, float high, float deep, int color) {}

    /** Puts boxes together. The ones of a part move with it, and with the part that it hangs from. */
    static final class Maker {
        private final NativeImage image = new NativeImage(SIDE, SIDE, true);
        private final MeshDefinition mesh = new MeshDefinition();
        private final Map<String, PartDefinition> parts = new HashMap<>();
        private int u;
        private int v;
        private int row;

        Maker() {
            parts.put(
                    "all",
                    mesh.getRoot().addOrReplaceChild("all", CubeListBuilder.create(), PartPose.offset(0, FEET, 0)));
        }

        Maker part(String name, String from, float x, float y, float z, Box... boxes) {
            CubeListBuilder cubes = CubeListBuilder.create();
            for (Box box : boxes) {
                int deep = Mth.ceil(box.deep);
                int across = 2 * (deep + Mth.ceil(box.wide));
                int tall = deep + Mth.ceil(box.high);
                if (u + across > SIDE) {
                    u = 0;
                    v += row;
                    row = 0;
                }
                paint(box.color, across, tall, deep);
                cubes.texOffs(u, v).addBox(box.x, box.y, box.z, box.wide, box.high, box.deep);
                u += across;
                row = Math.max(row, tall);
            }
            parts.put(name, parts.get(from).addOrReplaceChild(name, cubes, PartPose.offset(x, y, z)));
            return this;
        }

        /** Not all of it is the same: lighter above, darker below and a little of every tone. */
        private void paint(int color, int across, int tall, int deep) {
            for (int y = 0; y < tall && v + y < SIDE; y++) {
                for (int x = 0; x < across; x++) {
                    float grain = Mth.frac(Mth.sin((u + x) * 12.99F + (v + y) * 78.23F) * 43758.547F) - 0.5F;
                    float light = 0.09F * grain + (y < deep ? 0.05F : 0.02F - 0.13F * (y - deep) / (tall - deep));
                    image.setPixel(
                            u + x, v + y, Colors.mix(color, light > 0 ? 0xFFFFFFFF : 0xFF000000, Math.abs(light)));
                }
            }
        }

        Figure make(String name) {
            LayerDefinition layer = LayerDefinition.create(mesh, SIDE, SIDE);
            return new Figure(Paint.put(name, image), layer.bakeRoot(), layer.bakeRoot());
        }
    }

    private static final class Body extends Model<Consumer<Pose>> {
        private final Pose pose;

        Body(ModelPart root) {
            super(root, RenderTypes::entityCutout);
            pose = new Pose(root);
        }

        @Override
        public void setupAnim(Consumer<Pose> state) {
            super.setupAnim(state);
            state.accept(pose);
        }
    }

    /** Its parts, to move them. */
    static final class Pose {
        private final Map<String, ModelPart> parts = new HashMap<>();

        Pose(ModelPart root) {
            var find = root.createPartLookup();
            for (String name : NAMES) {
                ModelPart part = find.apply(name);
                if (part != null) {
                    parts.put(name, part);
                }
            }
        }

        ModelPart part(String name) {
            return parts.getOrDefault(name, NOTHING);
        }
    }

    private static final String[] NAMES = {
        "all",
        "body",
        "head",
        "tail",
        "tail2",
        "tail3",
        "right_wing",
        "left_wing",
        "right_foot",
        "left_foot",
        "right_back",
        "left_back",
        "right_arm",
        "left_arm",
        "fire",
        "drop0",
        "drop1",
        "drop2",
        "ring"
    };
    private static final ModelPart NOTHING = new ModelPart(java.util.List.of(), Map.of());

    private final Identifier texture;
    private final Body body;
    /** Another one for the menu, where the game does not call to move it. */
    private final ModelPart shown;

    private final Pose shownPose;
    private final Model.Simple simple;

    private Figure(Identifier texture, ModelPart root, ModelPart shown) {
        this.texture = texture;
        this.shown = shown;
        body = new Body(root);
        shownPose = new Pose(shown);
        simple = new Model.Simple(shown, RenderTypes::entityCutout);
    }

    /** Draws it with its feet at a place, seen from the camera. */
    void submit(
            PoseStack pose,
            SubmitNodeCollector to,
            float x,
            float y,
            float z,
            float turn,
            float size,
            int light,
            Consumer<Pose> moves) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.rotateDegrees(com.mojang.math.Axis.YP, 180 - turn);
        pose.scale(-size, -size, size);
        pose.translate(0, -FEET / 16, 0);
        submit(pose, to, light, moves);
        pose.popPose();
    }

    /** Draws it where the pose is, as any other of the game's models. */
    void submit(PoseStack pose, SubmitNodeCollector to, int light, Consumer<Pose> moves) {
        to.submitModel(
                body, moves, pose, RenderTypes.entityCutout(texture), light, OverlayTexture.NO_OVERLAY, -1, null, 0);
    }

    /** Draws it in the menu, with its feet at a pixel. */
    void show(Canvas canvas, float middle, float ground, float block, float turned, Consumer<Pose> moves) {
        for (ModelPart part : shown.getAllParts()) {
            part.resetPose();
        }
        moves.accept(shownPose);
        float scale = Minecraft.getInstance().getWindow().getGuiScale();
        canvas.graphics()
                .skin(
                        simple,
                        texture,
                        block / scale,
                        -8,
                        turned,
                        -0.4F,
                        Math.round((middle - block) / scale),
                        Math.round((ground - 1.6F * block) / scale),
                        Math.round((middle + block) / scale),
                        Math.round((ground + 0.4F * block) / scale));
    }
}
