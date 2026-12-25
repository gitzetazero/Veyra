// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Level;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Colors;
import dev.veyra.core.ui.Icon;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** Another sky. What is far away in the world takes its colour, so that one ends where the other begins. */
public final class Sky extends Module {
    /** See the end of `sky.fsh`: both have to be the same. */
    private static final float HORIZON = 0.17F;

    private static final float HORIZON_MIX = 0.65F;

    private final Choice style = has(new Choice("sky", "aurora", "nebula", "crystal", "silk"));
    private final Tint tint = has(new Tint(0));
    private final Level speed = has(Level.percent("speed"));
    private final Level light = has(Level.percent("light"));
    private final Toggle clouds = has(new Toggle("clouds", false));
    /** Its own clock, so that changing the speed does not make it jump. */
    private float moment = 30;

    private float last;

    public Sky() {
        super("sky", Icon.SKY, Category.WORLD);
    }

    public boolean clouds() {
        return clouds.on();
    }

    private float moment() {
        float now = Visuals.now();
        moment += Math.clamp(now - last, 0, 0.1F) * speed.part();
        last = now;
        return moment;
    }

    /** The colour of the horizon, for the fog. */
    public void fog(Vector4f color) {
        int far = Colors.mix(tint.at(0), tint.at(1), HORIZON_MIX);
        color.set(red(far) * HORIZON, green(far) * HORIZON, blue(far) * HORIZON, color.w);
    }

    public void draw(RenderPass pass) {
        int a = tint.at(0);
        int b = tint.at(1);
        // The shader takes what it needs from the four columns.
        Matrix4f values = new Matrix4f(
                red(a),
                green(a),
                blue(a),
                moment(),
                red(b),
                green(b),
                blue(b),
                light.part(),
                style.index(),
                0,
                0,
                0,
                0,
                0,
                0,
                1);
        GpuBufferSlice transforms =
                RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), values);
        pass.pushDebugGroup(() -> "VEYRA sky");
        pass.setPipeline(RenderSystem.getCompiledPipeline(world(), pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.draw(3, 1, 0, 0);
        pass.popDebugGroup();
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        GuiGraphicsExtractor graphics = canvas.graphics();
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle bounds = new ScreenRectangle(x, y, width, height).transformMaxBounds(pose);
        ScreenRectangle only = graphics.scissorStack.peek();
        graphics.guiRenderState.addGuiElement(new Picture(
                pose,
                x,
                y,
                width,
                height,
                moment(),
                style.index(),
                tint.at(0),
                tint.at(1),
                light.part() / 2,
                only,
                only == null ? bounds : only.intersection(bounds)));
    }

    private static float red(int color) {
        return (color >> 16 & 0xFF) / 255F;
    }

    private static float green(int color) {
        return (color >> 8 & 0xFF) / 255F;
    }

    private static float blue(int color) {
        return (color & 0xFF) / 255F;
    }

    private static RenderPipeline world() {
        return RenderPipelines.dynamicPipeline(
                null,
                "veyra_sky",
                nothing -> RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                        .withLocation(VeyraClient.id("pipeline/sky"))
                        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                        .withVertexShader(VeyraClient.id("core/sky"))
                        .withFragmentShader(VeyraClient.id("core/sky"))
                        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                        .withColorTargetState(ColorTargetState.DEFAULT)
                        .build());
    }

    private static final GuiPipeline FLAT = GuiPipeline.of(() -> RenderPipelines.dynamicPipeline(
            null,
            "veyra_sky_flat",
            nothing -> RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(VeyraClient.id("pipeline/sky_flat"))
                    .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withVertexShader(VeyraClient.id("core/sky"))
                    .withFragmentShader(VeyraClient.id("core/sky"))
                    .withShaderDefine("FLAT")
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .build()));

    private record Picture(
            Matrix3x2f pose,
            float x,
            float y,
            float width,
            float height,
            float moment,
            int style,
            int from,
            int to,
            float light,
            @Nullable ScreenRectangle scissorArea,
            @Nullable ScreenRectangle bounds)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer vertices) {
            corner(vertices, x, y, 0);
            corner(vertices, x, y + height, 1);
            corner(vertices, x + width, y + height, 2);
            corner(vertices, x + width, y, 3);
        }

        private void corner(VertexConsumer vertices, float px, float py, int corner) {
            // The third number is the time: this shape has no depth.
            vertices.addVertex(
                            pose.m00() * px + pose.m10() * py + pose.m20(),
                            pose.m01() * px + pose.m11() * py + pose.m21(),
                            moment)
                    .setUv(style * 4 + corner, to & 0xFFFFFF)
                    .setColor(red(from), green(from), blue(from), light);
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
}
