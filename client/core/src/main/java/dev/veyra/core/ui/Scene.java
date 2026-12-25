// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.veyra.core.VeyraClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** The living place behind the menus. The graphics card draws all of it, as a row of thin rectangles. */
public final class Scene {
    private static final GuiPipeline PIPELINE = GuiPipeline.of(() -> RenderPipelines.dynamicPipeline(
            null,
            "veyra_scene",
            nothing -> RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(VeyraClient.id("pipeline/scene"))
                    .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withVertexShader(VeyraClient.id("core/scene"))
                    .withFragmentShader(VeyraClient.id("core/scene"))
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .build()));

    private static final int COLUMNS = 400;

    private static final int RISING = 2600;
    /** Where the lights start: a moment with many of them. */
    private static final float FIRST = 38;

    private static long opened;
    private static long last;
    private static float lookX;
    private static float lookY;

    private Scene() {}

    /** Milliseconds since it was seen for the first time. */
    public static long since() {
        return opened == 0 ? 0 : Util.getMillis() - opened;
    }

    /** Follows the time and the mouse: once each time that something is drawn behind a menu. */
    public static void move() {
        Minecraft minecraft = Minecraft.getInstance();
        long now = Util.getMillis();
        // The game's own loading screen covers it at first.
        if (opened == 0 && minecraft.gui.overlay() == null) {
            opened = now;
        }
        Window window = minecraft.getWindow();
        float follow = 1 - (float) Math.exp(-Math.min(200, now - last) / 260.0);
        last = now;
        lookX += (aim(minecraft.mouseHandler.getScaledXPos(window), window.getGuiScaledWidth()) - lookX) * follow;
        lookY += (aim(minecraft.mouseHandler.getScaledYPos(window), window.getGuiScaledHeight()) - lookY) * follow;
    }

    public static void draw(GuiGraphicsExtractor graphics, int width, int height) {
        float left = 1 - Math.min(1, since() / (float) RISING);
        float rise = 1 - left * left * left;
        graphics.guiRenderState.addGuiElement(
                new Picture(width, height, FIRST + since() / 1000F, lookX, -lookY, rise, rise * rise));
    }

    /** Where the mouse is, sideways from the middle: -1 to 1. */
    public static float look() {
        return lookX;
    }

    public static float lookUp() {
        return -lookY;
    }

    private static float aim(double mouse, int side) {
        return side == 0 ? 0 : (float) Math.clamp(mouse / side * 2 - 1, -1, 1);
    }

    private record Picture(int width, int height, float time, float lookX, float lookY, float rise, float glow)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer to) {
            // The lights are worked out at each corner instead of at each pixel.
            for (int i = 0; i < COLUMNS; i++) {
                float left = (float) width * i / COLUMNS;
                float right = (float) width * (i + 1) / COLUMNS;
                corner(to, left, 0);
                corner(to, left, height);
                corner(to, right, height);
                corner(to, right, 0);
            }
        }

        private void corner(VertexConsumer to, float x, float y) {
            to.addVertex(x, y, time).setUv(lookX, lookY).setColor(rise, glow, 0, 1);
        }

        @Override
        public GuiPipeline pipeline() {
            return PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }

        @Override
        public @Nullable ScreenRectangle scissorArea() {
            return null;
        }

        @Override
        public ScreenRectangle bounds() {
            return new ScreenRectangle(0, 0, width, height);
        }
    }
}
