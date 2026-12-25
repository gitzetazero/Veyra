// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.ui.Canvas;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/**
 * Shapes made of light. All of them go to the graphics card together, however many there are, and what is in front of
 * them hides them as anything else in the world.
 */
public final class Glow {
    /** The shapes that the shader knows, in its order. */
    public enum Shape {
        DISC,
        RING,
        SPARKLE,
        RIBBON,
        WING,
        SEAL,
        RIPPLE,
        BLOOM,
        PANE,
        BEAM,
        FLAKE,
        SOLID,
        STREAK,
        BOLT,
        GLYPH,
        STEP,
        FLAME
    }

    private record Stage(@Nullable OitStage oit) {}

    static final RenderType WORLD = RenderType.create(
            "veyra_glow",
            RenderSetup.builder(
                            stage -> RenderPipelines.dynamicPipeline(new Stage(stage), "veyra_glow", Glow::pipeline))
                    .createRenderSetup());

    /** The same shapes on a screen. */
    public static final GuiPipeline FLAT = GuiPipeline.of(() -> RenderPipelines.dynamicPipeline(
            null,
            "veyra_glow_flat",
            nothing -> RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                    .withLocation(VeyraClient.id("pipeline/glow_flat"))
                    .withVertexShader(VeyraClient.id("core/glow"))
                    .withFragmentShader(VeyraClient.id("core/glow"))
                    .withShaderDefine("FLAT")
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withCull(false)
                    .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
                    .build()));

    private static final int MOMENTS = 1024;

    private VertexConsumer to;

    private static RenderPipeline pipeline(Stage stage) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withVertexShader(VeyraClient.id("core/glow"))
                .withFragmentShader(VeyraClient.id("core/glow"))
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withCull(false)
                // Light does not hide what is behind it.
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
        return RenderPipelines.finishDynamicPipeline(
                builder,
                "veyra_glow",
                true,
                stage.oit(),
                // It covers a little of what is behind: otherwise there would be no colour left by day.
                plain -> plain.withShaderDefine("COVERS")
                        .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)),
                together -> together.withShaderDefine("OIT_ADDITIVE"),
                null,
                null);
    }

    public Glow to(VertexConsumer next) {
        to = next;
        return this;
    }

    /** One corner. `u` and `v` go from 0 to 1 over the shape and `moment` over its life. */
    public void corner(Shape shape, float x, float y, float z, float u, float v, float moment, int color) {
        int whole = Math.floorMod((int) (moment * MOMENTS), MOMENTS);
        to.addVertex(x, y, z)
                .setUv(2 * shape.ordinal() + 0.5F + u, 2 * whole + 0.5F + v)
                .setColor(color);
    }

    /** A shape that lies in the plane of two directions, each half as long as its side. */
    public void flat(
            Shape shape,
            float x,
            float y,
            float z,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float moment,
            int color) {
        corner(shape, x - ax - bx, y - ay - by, z - az - bz, 0, 0, moment, color);
        corner(shape, x + ax - bx, y + ay - by, z + az - bz, 1, 0, moment, color);
        corner(shape, x + ax + bx, y + ay + by, z + az + bz, 1, 1, moment, color);
        corner(shape, x - ax + bx, y - ay + by, z - az + bz, 0, 1, moment, color);
    }

    /** A shape on the ground. */
    public void ground(Shape shape, float x, float y, float z, float size, float moment, int color) {
        flat(shape, x, y, z, size, 0, 0, 0, 0, size, moment, color);
    }

    /** A shape on a screen, in the pixels of a canvas, from one colour at its left to another at its right. */
    public static void show(
            Canvas canvas, Shape shape, float x, float y, float width, float height, float moment, int from, int to) {
        show(canvas, shape, x, y + height, x + width, y + height, x + width, y, x, y, moment, from, to, to, from);
    }

    /** The part of a square shape that is inside a rectangle, to the exact pixel. */
    public static void within(
            Canvas canvas,
            Shape shape,
            float x,
            float y,
            float side,
            int left,
            int top,
            int wide,
            int high,
            int from,
            int to) {
        float x0 = Math.max(x, left);
        float y0 = Math.max(y, top);
        float x1 = Math.min(x + side, left + wide);
        float y1 = Math.min(y + side, top + high);
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        GuiGraphicsExtractor graphics = canvas.graphics();
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle bounds = new ScreenRectangle((int) x0, (int) y0, (int) (x1 - x0) + 2, (int) (y1 - y0) + 2)
                .transformMaxBounds(pose);
        ScreenRectangle only = graphics.scissorStack.peek();
        float u0 = (x0 - x) / side;
        float u1 = (x1 - x) / side;
        float v0 = (y0 - y) / side;
        float v1 = (y1 - y) / side;
        graphics.guiRenderState.addGuiElement(new Flat(
                pose,
                shape,
                new float[] {x0, y1, x1, y1, x1, y0, x0, y0},
                new float[] {u0, v0, u1, v0, u1, v1, u0, v1},
                0,
                new int[] {canvas.seen(from), canvas.seen(to), canvas.seen(to), canvas.seen(from)},
                only,
                only == null ? bounds : only.intersection(bounds)));
    }

    private static final float[] WHOLE = {0, 0, 1, 0, 1, 1, 0, 1};

    /** A shape on a screen between four corners: the two below and the two above, that one from right to left. */
    public static void show(
            Canvas canvas,
            Shape shape,
            float ax,
            float ay,
            float bx,
            float by,
            float cx,
            float cy,
            float dx,
            float dy,
            float moment,
            int a,
            int b,
            int c,
            int d) {
        GuiGraphicsExtractor graphics = canvas.graphics();
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        float left = Math.min(Math.min(ax, bx), Math.min(cx, dx));
        float right = Math.max(Math.max(ax, bx), Math.max(cx, dx));
        float top = Math.min(Math.min(ay, by), Math.min(cy, dy));
        float bottom = Math.max(Math.max(ay, by), Math.max(cy, dy));
        ScreenRectangle bounds = new ScreenRectangle(
                        (int) left, (int) top, (int) (right - left) + 2, (int) (bottom - top) + 2)
                .transformMaxBounds(pose);
        ScreenRectangle only = graphics.scissorStack.peek();
        graphics.guiRenderState.addGuiElement(new Flat(
                pose,
                shape,
                new float[] {ax, ay, bx, by, cx, cy, dx, dy},
                WHOLE,
                moment,
                new int[] {canvas.seen(a), canvas.seen(b), canvas.seen(c), canvas.seen(d)},
                only,
                only == null ? bounds : only.intersection(bounds)));
    }

    private record Flat(
            Matrix3x2f pose,
            Shape shape,
            float[] at,
            float[] part,
            float moment,
            int[] colors,
            @Nullable ScreenRectangle scissorArea,
            @Nullable ScreenRectangle bounds)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer vertices) {
            int whole = Math.floorMod((int) (moment * MOMENTS), MOMENTS);
            for (int i = 0; i < 4; i++) {
                vertices.addVertexWith2DPose(pose, at[2 * i], at[2 * i + 1])
                        .setUv(2 * shape.ordinal() + 0.5F + part[2 * i], 2 * whole + 0.5F + part[2 * i + 1])
                        .setColor(colors[i]);
            }
        }

        @Override
        public GuiPipeline pipeline() {
            return FLAT;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }
    }

    /** The same colour with this part of its strength. */
    public static int fade(int color, float amount) {
        return Math.round((color >>> 24) * Math.clamp(amount, 0, 1)) << 24 | color & 0xFFFFFF;
    }
}
