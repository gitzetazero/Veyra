// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.veyra.core.VeyraClient;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** The mark and the name, side by side. They are drawn once for the size that they have on the screen. */
public final class Logo {
    private static final Identifier ID = VeyraClient.id("logo");
    private static final float WIDE = 124;
    private static final float HIGH = 33;
    private static final String LEFT = "M2.5 6h8.6L20 27h-7.6z";
    private static final String RIGHT = "M20.9 6h8.6L20 27l-4.15-9.8z";
    /** Made by `tools/logo.mjs`. */
    private static final String NAME =
            "M45.88 25.5L38.71 7.5L42.49 7.5L47.81 21.33L53.08 7.5L56.86 7.5L49.71 25.5L45.88 25.5z"
                    + "M59.02 25.5L59.02 7.5L70.41 7.5L70.41 10.71L62.54 10.71L62.54 14.8L69.33 14.8L69.33 17.94L62"
                    + ".54 17.94L62.54 22.29L70.51 22.29L70.51 25.5L59.02 25.5z"
                    + "M78.77 25.5L78.77 17.91L72.39 7.5L76.4 7.5L80.52 14.39L84.66 7.5L88.67 7.5L82.29 17.89L82.29"
                    + " 25.5L78.77 25.5z"
                    + "M90.8 25.5L90.8 7.5L97.49 7.5Q99.39 7.5 100.86 8.25Q102.32 8.99 103.15 10.29Q103.97 11.59 10"
                    + "3.97 13.31Q103.97 15.09 103.02 16.44Q102.07 17.79 100.52 18.48L104.69 25.5L100.7 25.5L97.03 "
                    + "19.12L94.33 19.12L94.33 25.5L90.8 25.5z"
                    + "M94.33 15.91L97.51 15.91Q98.31 15.91 98.94 15.57Q99.57 15.24 99.94 14.65Q100.32 14.06 100.32"
                    + " 13.31Q100.32 12.15 99.48 11.43Q98.65 10.71 97.33 10.71L94.33 10.71L94.33 15.91z"
                    + "M105.64 25.5L112.74 7.5L116.49 7.5L123.59 25.5L119.86 25.5L118.32 21.54L110.91 21.54L109.37 "
                    + "25.5L105.64 25.5z"
                    + "M112.07 18.43L117.16 18.43L114.61 11.9L112.07 18.43z";

    private static TextureResources texture;
    private static int size;

    private Logo() {}

    /** Draws it around a point. Everything is in units of the game's interface. */
    public static void draw(GuiGraphicsExtractor graphics, int middleX, int middleY, int height, float visible) {
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        int high = height * scale;
        int wide = Math.round(high * WIDE / HIGH);
        if (size != high) {
            make(wide, high);
        }
        graphics.pose().pushMatrix();
        graphics.pose().scale(1F / scale);
        int color = Math.round(visible * 255) << 24 | Colors.TEXT & 0xFFFFFF;
        int x = middleX * scale - wide / 2;
        int y = middleY * scale - high / 2;
        graphics.blit(GuiPipeline.TEXTURED, ID, x, y, 0, 0, wide, high, wide, high, color);
        graphics.pose().popMatrix();
    }

    private static void make(int wide, int high) {
        float scale = high / HIGH;
        float[] cover = new float[wide * high];
        List<List<float[]>> solid = Path.parse(LEFT + NAME);
        Mask.fill(cover, wide, solid, scale, 1);
        Mask.fill(cover, wide, Path.parse(RIGHT), scale, 0.5F);
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(ID);
            texture.close();
        }
        try (NativeImage image = new NativeImage(wide, high, true)) {
            for (int i = 0; i < cover.length; i++) {
                image.setPixel(i % wide, i / wide, Math.round(Math.min(1, cover[i]) * 255) << 24 | 0xFFFFFF);
            }
            texture = TextureResources.from2dImage(ID::toString, image);
        }
        Minecraft.getInstance().getTextureManager().registerProvider(ID, new ExternalTextureProvider(texture));
        size = high;
    }
}
