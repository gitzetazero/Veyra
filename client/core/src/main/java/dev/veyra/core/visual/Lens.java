// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.ui.Canvas;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * What VEYRA does to the whole picture at once, on the graphics card. Nothing of this takes any work while the modules
 * that need it are off.
 */
public final class Lens {
    /** One program that goes over every point of the screen, and how many pictures it reads. */
    record Pass(String name, int pictures, @Nullable BlendFunction blend) {
        private static final BindGroupLayout[] PICTURES = {
            BindGroupLayouts.SAMPLER0, BindGroupLayouts.SAMPLER0_SAMPLER1, BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2
        };

        Pass(String name, int pictures) {
            this(name, pictures, null);
        }

        private RenderPipeline pipeline() {
            return RenderPipelines.dynamicPipeline(
                    null,
                    "veyra_" + name,
                    nothing -> RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                            .withLocation(VeyraClient.id("pipeline/" + name))
                            .withVertexShader(VeyraClient.id("core/lens"))
                            .withFragmentShader(VeyraClient.id("core/" + name))
                            .withBindGroupLayout(PICTURES[pictures - 1])
                            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                            .withColorTargetState(
                                    blend == null ? ColorTargetState.DEFAULT : new ColorTargetState(blend))
                            .build());
        }

        void run(GpuTextureView to, Matrix4f view, Matrix4f values, float strength, GpuTextureView... from) {
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                    .writeTransform(view, new Vector4f(strength, 1, 1, 1), new Vector3f(), values);
            try (RenderPass pass = RenderSystem.getDevice()
                    .createCommandEncoder()
                    .createRenderPass(() -> "VEYRA " + name, RenderPassLayouts.COLOR_ONLY, to)) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline(), pass.activeSubpass()));
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                for (int i = 0; i < from.length; i++) {
                    pass.setUniform(
                            "Sampler" + i,
                            from[i],
                            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                }
                pass.draw(3, 1, 0, 0);
            }
        }
    }

    /** The world as it has just been drawn, before the hands. */
    record Frame(RenderTarget main, CameraRenderState camera) {
        GpuTextureView depth() {
            return main.getDepthTextureView();
        }

        GpuTextureView color() {
            return copied(main);
        }

        void run(Pass pass, Matrix4f values, float strength, GpuTextureView... from) {
            pass.run(main.getColorTextureView(), camera.viewRotationMatrix, values, strength, from);
        }
    }

    /** Something that changes the picture of the world. */
    interface Painter {
        void paint(Frame frame);
    }

    private static final HandLens HANDS = new HandLens();
    private static List<Painter> painters = List.of();

    private static @Nullable TextureTarget copy;
    private static @Nullable TextureTarget mirror;
    /** Until when somebody wants to see the game inside a menu. */
    private static float looked = -1;

    private Lens() {}

    /** The modules that are on have changed. */
    static void list() {
        // The order matters: what moves or loses its sharpness goes after what is part of the world.
        painters = List.of(Modules.WATER, Modules.RAYS, Modules.FOCUS, Modules.BLUR).stream()
                .filter(module -> module.on())
                .map(Painter.class::cast)
                .toList();
    }

    /** The picture as it is now. A program cannot read what it is painting. */
    private static GpuTextureView copied(RenderTarget main) {
        copy = like(copy, "VEYRA copy", main.width, main.height);
        copy.copyColorFrom(main);
        return copy.getColorTextureView();
    }

    static TextureTarget like(@Nullable TextureTarget old, String name, int width, int height) {
        if (old == null) {
            return new TextureTarget(name, width, height, GpuFormat.RGBA8_UNORM, null);
        }
        if (old.width != width || old.height != height) {
            old.resize(width, height);
        }
        return old;
    }

    /** Only the ground and the walls have been drawn. */
    public static void ground(RenderTarget main, CameraRenderState camera) {
        Modules.GROUND.paint(new Frame(main, camera));
    }

    /** The world is complete and the hands are not there yet. */
    public static void world(RenderTarget main, CameraRenderState camera) {
        if (!painters.isEmpty()) {
            Frame frame = new Frame(main, camera);
            for (Painter painter : painters) {
                painter.paint(frame);
            }
        }
    }

    /** The hands have just been drawn, and only they have a depth in `depth`. */
    public static void hands(RenderTarget main, GpuTextureView depth, CameraRenderState camera) {
        if (camera.isFirstPerson) {
            HANDS.paint(main, depth, camera);
        }
    }

    /** The main hand is about to be drawn with something in it. */
    public static void hold(Matrix4fc pose, int way) {
        HANDS.hold(pose, way);
    }

    /** Everything but what is on the screen itself has been drawn. */
    public static void last(RenderTarget main) {
        if (Modules.GRADE.on()) {
            Modules.GRADE.paint(main, copied(main));
        }
        if (Visuals.now() < looked) {
            mirror = like(mirror, "VEYRA mirror", main.width, main.height);
            mirror.copyColorFrom(main);
        }
    }

    /**
     * Shows part of the game itself in a menu, so that what a module does is seen at once.
     *
     * @param middleX the middle of that part, from 0 to 1
     * @param wide how much of the width of the game is seen
     */
    static boolean show(Canvas canvas, int x, int y, int width, int height, float middleX, float middleY, float wide) {
        if (Minecraft.getInstance().level == null) {
            return false;
        }
        looked = Visuals.now() + 0.5F;
        if (mirror == null || mirror.getColorTextureView() == null) {
            return false;
        }
        float half = wide / 2;
        float tall = half * mirror.width / mirror.height * height / width;
        GuiGraphicsExtractor graphics = canvas.graphics();
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle bounds = new ScreenRectangle(x, y, width, height).transformMaxBounds(pose);
        ScreenRectangle only = graphics.scissorStack.peek();
        graphics.guiRenderState.addGuiElement(new Glass(
                pose,
                TextureSetup.singleTexture(
                        mirror.getColorTextureView(),
                        RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
                new float[] {x, y, x + width, y + height},
                new float[] {middleX - half, 1 - middleY + tall, middleX + half, 1 - middleY - tall},
                canvas.seen(0xFFFFFFFF),
                only,
                only == null ? bounds : only.intersection(bounds)));
        return true;
    }

    private record Glass(
            Matrix3x2f pose,
            TextureSetup textureSetup,
            float[] at,
            float[] seen,
            int color,
            @Nullable ScreenRectangle scissorArea,
            @Nullable ScreenRectangle bounds)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer vertices) {
            for (int i = 0; i < 4; i++) {
                int side = i / 2 * 2;
                int end = i == 1 || i == 2 ? 3 : 1;
                vertices.addVertexWith2DPose(pose, at[side], at[end])
                        .setUv(seen[side], seen[end])
                        .setColor(color);
            }
        }

        @Override
        public GuiPipeline pipeline() {
            return GuiPipeline.TEXTURED;
        }
    }

    static float red(int color) {
        return (color >> 16 & 0xFF) / 255F;
    }

    static float green(int color) {
        return (color >> 8 & 0xFF) / 255F;
    }

    static float blue(int color) {
        return (color & 0xFF) / 255F;
    }

    /** Four numbers for a program: a colour and one more. */
    static void put(Matrix4f values, int column, int color, float more) {
        values.setColumn(column, new Vector4f(red(color), green(color), blue(color), more));
    }
}
